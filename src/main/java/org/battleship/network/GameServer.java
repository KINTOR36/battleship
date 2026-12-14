package org.battleship.network;

import org.battleship.model.Board;
import org.battleship.model.CellState;

import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

public class GameServer {
    private static final int PORT = 8000;
    private static final String LOG_FILE = "server.log";
    private static final String STATS_FILE = "stats.txt";
    private static final Map<String, Room> rooms = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        ServerSocket serverSocket = new ServerSocket(PORT);
        log("Сервер запущен на порту " + PORT);

        while (true) {
            Socket socket = serverSocket.accept();
            log("Подключился клиент: " + socket.getInetAddress());
            new Thread(new ClientHandler(socket)).start();
        }
    }

    public static synchronized void log(String message) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String line = "[" + time + "] " + message;
        System.out.println(line);
        try (FileWriter fw = new FileWriter(LOG_FILE, true);
             BufferedWriter bw = new BufferedWriter(fw)) {
            bw.write(line);
            bw.newLine();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void saveStats(String winner, String loser) {
        try (FileWriter fw = new FileWriter(STATS_FILE, true);
             BufferedWriter bw = new BufferedWriter(fw)) {
            bw.write(winner + " победил, " + loser + " проиграл");
            bw.newLine();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void sendBoardToPlayer(ClientHandler player, Board board) {
        Message updateMsg = new Message(Message.Type.BOARD_UPDATED);
        updateMsg.myBoardState = new CellState[10][10];
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                updateMsg.myBoardState[i][j] = board.getCell(i, j).hasShip() ? CellState.SHIP : CellState.EMPTY;
            }
        }
        player.sendMessage(updateMsg);
    }

    static class Room {
        String name;
        ClientHandler player1;
        ClientHandler player2;
        Board board1;
        Board board2;
        ClientHandler currentPlayer;
        boolean player1Ready = false;
        boolean player2Ready = false;

        Room(String name, ClientHandler p1) {
            this.name = name;
            this.player1 = p1;
            this.board1 = new Board();
            this.board2 = new Board();
            this.currentPlayer = p1;
        }
    }

    static class ClientHandler implements Runnable {
        private Socket socket;
        private ObjectInputStream in;
        private ObjectOutputStream out;
        private Room room;
        private String playerName;

        public ClientHandler(Socket socket) {
            this.socket = socket;
            try {
                out = new ObjectOutputStream(socket.getOutputStream());
                in = new ObjectInputStream(socket.getInputStream());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        public String getName() {
            return this.playerName != null ? this.playerName : "Неизвестный";
        }

        public void sendMessage(Message msg) {
            try {
                out.writeObject(msg);
                out.flush();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        @Override
        public void run() {
            try {
                while (true) {
                    Message msg = (Message) in.readObject();

                    if (msg.type == Message.Type.CONNECT) {
                        this.playerName = msg.playerName;
                        log("Игрок подключился: " + this.playerName + " (" + socket.getInetAddress() + ")");
                    } 
                    else if (msg.type == Message.Type.CREATE_ROOM) {
                        room = new Room(msg.roomName, this);
                        rooms.put(msg.roomName, room);
                        log("Создана комната '" + msg.roomName + "' игроком " + this.getName());
                        sendBoardToPlayer(this, room.board1);
                        this.sendMessage(new Message(Message.Type.LOG, "Комната создана. Ожидание второго игрока..."));
                    } 
                    else if (msg.type == Message.Type.JOIN_ROOM) {
                        room = rooms.get(msg.roomName);
                        if (room != null && room.player2 == null) {
                            room.player2 = this;
                            log("Игрок " + this.getName() + " присоединился к комнате '" + msg.roomName + "'");
                            sendBoardToPlayer(this, room.board2);
                            room.player1.sendMessage(new Message(Message.Type.LOG, "Второй игрок присоединился! Ожидание начала игры..."));
                            this.sendMessage(new Message(Message.Type.LOG, "Вы присоединились! Ожидание начала игры..."));
                        } else if (room != null) {
                            this.sendMessage(new Message(Message.Type.LOG, "Комната '" + msg.roomName + "' уже заполнена."));
                        }
                    } 
                    else if (msg.type == Message.Type.GET_ROOMS) {
                        StringBuilder sb = new StringBuilder();
                        for (Room r : rooms.values()) {
                            if (r.player2 == null) {
                                sb.append(r.name).append(" (Хост: ").append(r.player1.getName()).append(")\n");
                            }
                        }
                        Message resp = new Message(Message.Type.ROOM_LIST);
                        resp.text = sb.length() == 0 ? "Нет доступных комнат. Создайте новую!" : sb.toString();
                        this.sendMessage(resp);
                    } 
                    else if (msg.type == Message.Type.GET_STATS) {
                        Map<String, Integer> wins = new HashMap<>();
                        File statsFile = new File(STATS_FILE);
                        if (statsFile.exists()) {
                            try (BufferedReader br = new BufferedReader(new FileReader(statsFile))) {
                                String line;
                                while ((line = br.readLine()) != null) {
                                    if (line.contains("победил")) {
                                        String winner = line.split(" победил")[0].trim();
                                        wins.put(winner, wins.getOrDefault(winner, 0) + 1);
                                    }
                                }
                            } catch (Exception e) {  }
                        }
                        StringBuilder top10 = new StringBuilder("ТОП-10 ИГРОКОВ:\n\n");
                        wins.entrySet().stream()
                                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                                .limit(10)
                                .forEach(entry -> top10.append(String.format("%-15s : %d побед\n", entry.getKey(), entry.getValue())));
                        
                        if (wins.isEmpty()) top10.append("Пока нет сыгранных игр.\n");

                        Message statsMsg = new Message(Message.Type.STATS);
                        statsMsg.text = top10.toString();
                        this.sendMessage(statsMsg);
                    } 
                    else if (msg.type == Message.Type.RESHUFFLE_BOARD) {
                        if (room != null) {
                            Board newBoard = new Board();
                            if (this == room.player1) room.board1 = newBoard;
                            else room.board2 = newBoard;
                            sendBoardToPlayer(this, newBoard);
                        }
                    } 
                    else if (msg.type == Message.Type.READY_TO_PLAY) {
                        if (room != null) {
                            if (this == room.player1) room.player1Ready = true;
                            else room.player2Ready = true;
                            log(this.getName() + " готов к игре.");

                            if (room.player1Ready && room.player2Ready) {
                                Message startMsg1 = new Message(Message.Type.START_GAME);
                                startMsg1.nextTurnPlayer = room.player1.getName();
                                room.player1.sendMessage(startMsg1);

                                Message startMsg2 = new Message(Message.Type.START_GAME);
                                startMsg2.nextTurnPlayer = room.player1.getName();
                                room.player2.sendMessage(startMsg2);
                                log("Игра в комнате '" + room.name + "' началась!");
                            } else {
                                this.sendMessage(new Message(Message.Type.LOG, "Ожидание готовности второго игрока..."));
                            }
                        }
                    } 
                    else if (msg.type == Message.Type.SHOOT) {
                        if (room == null) continue;
                        if (room.currentPlayer != this) {
                            this.sendMessage(new Message(Message.Type.LOG, "Сейчас не ваш ход!"));
                            continue;
                        }

                        Board targetBoard = (this == room.player1) ? room.board2 : room.board1;
                        String shooterName = this.getName();
                        String targetName = (this == room.player1) ? room.player2.getName() : room.player1.getName();

                        int result = targetBoard.shoot(msg.row, msg.col);

                        Message resMsg = new Message(Message.Type.SHOOT_RESULT);
                        resMsg.row = msg.row;
                        resMsg.col = msg.col;
                        resMsg.result = result;
                        resMsg.shooterName = shooterName;
                        resMsg.text = shooterName + " выстрелил в " + msg.row + ":" + msg.col + " -> " +
                                (result == 1 ? "МИМО" : (result == 2 ? "ПОПАЛ" : "УБИЛ"));

                        if (result == 3) {
                            java.util.List<int[]> sunkCoords = targetBoard.getSunkShipCoordinates(msg.row, msg.col);
                            resMsg.sunkRows = new int[sunkCoords.size()];
                            resMsg.sunkCols = new int[sunkCoords.size()];
                            for (int i = 0; i < sunkCoords.size(); i++) {
                                resMsg.sunkRows[i] = sunkCoords.get(i)[0];
                                resMsg.sunkCols[i] = sunkCoords.get(i)[1];
                            }
                        }

                        if (result == 1) {
                            room.currentPlayer = (this == room.player1) ? room.player2 : room.player1;
                            resMsg.nextTurnPlayer = room.currentPlayer.getName();
                        } else {
                            resMsg.nextTurnPlayer = shooterName;
                        }

                        room.player1.sendMessage(resMsg);
                        room.player2.sendMessage(resMsg);
                        log(resMsg.text);

                        if (targetBoard.getShipsLeft() == 0) {
                            Message overMsg = new Message(Message.Type.GAME_OVER);
                            overMsg.text = shooterName + " ПОБЕДИЛ!";
                            room.player1.sendMessage(overMsg);
                            room.player2.sendMessage(overMsg);
                            saveStats(shooterName, targetName);
                            log("Игра в комнате '" + room.name + "' завершена. Победитель: " + shooterName);
                            rooms.remove(room.name);
                            break;
                        }
                    }
                }
            } catch (Exception e) {
                log("Клиент отключился: " + (this.playerName != null ? this.playerName : socket.getInetAddress().toString()));
            }
        }
    }
}