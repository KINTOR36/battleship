package org.battleship.network;

import org.battleship.model.Board;
import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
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
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static synchronized void saveStats(String winner, String loser) {
        try (FileWriter fw = new FileWriter(STATS_FILE, true);
             BufferedWriter bw = new BufferedWriter(fw)) {
            bw.write(winner + " победил, " + loser + " проиграл");
            bw.newLine();
        } catch (IOException e) { e.printStackTrace(); }
    }

    static class Room {
        String name;
        ClientHandler player1;
        ClientHandler player2;
        Board board1;
        Board board2;
        boolean isPlayer1Turn;

        Room(String name, ClientHandler p1) {
            this.name = name;
            this.player1 = p1;
            this.board1 = new Board();
            this.board2 = new Board();
            this.isPlayer1Turn = true;
        }
    }

    static class ClientHandler implements Runnable {
        private Socket socket;
        private ObjectInputStream in;
        private ObjectOutputStream out;
        private Room room;
        private boolean isPlayer1;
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
                        isPlayer1 = true;
                        rooms.put(msg.roomName, room);
                        log("Создана комната '" + msg.roomName + "' игроком " + this.getName());
                        sendMessage(new Message(Message.Type.LOG, "Ожидание второго игрока..."));
                    } 
                    else if (msg.type == Message.Type.JOIN_ROOM) {
                        room = rooms.get(msg.roomName);
                        if (room != null && room.player2 == null) {
                            room.player2 = this;
                            isPlayer1 = false;
                            log("Игрок " + this.getName() + " присоединился к комнате '" + msg.roomName + "'");
                            
                            Message startMsg = new Message(Message.Type.START_GAME);
                            room.player1.sendMessage(startMsg);
                            this.sendMessage(startMsg);
                        }
                    } 
                    else if (msg.type == Message.Type.SHOOT) {
                        if (room == null) continue;
                        
                        if (isPlayer1 && !room.isPlayer1Turn) continue;
                        if (!isPlayer1 && room.isPlayer1Turn) continue;

                        Board targetBoard = isPlayer1 ? room.board2 : room.board1;
                        String shooterName = this.getName();
                        String targetName = isPlayer1 ? room.player2.getName() : room.player1.getName();

                        int result = targetBoard.shoot(msg.row, msg.col);
                        
                        Message resMsg = new Message(Message.Type.SHOOT_RESULT);
                        resMsg.row = msg.row;
                        resMsg.col = msg.col;
                        resMsg.result = result;
                        resMsg.text = shooterName + " выстрелил в " + msg.row + ":" + msg.col + " -> Результат: " + (result == 1 ? "МИМО" : (result == 2 ? "ПОПАЛ" : "УБИЛ"));
                        
                        room.player1.sendMessage(resMsg);
                        room.player2.sendMessage(resMsg);
                        log(resMsg.text);

                        if (result == 1) { 
                            room.isPlayer1Turn = !room.isPlayer1Turn;
                        } else if (result == 2 || result == 3) { 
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
                }
            } catch (Exception e) {
                log("Клиент отключился: " + (this.playerName != null ? this.playerName : socket.getInetAddress().toString()));
            }
        }

        public void sendMessage(Message msg) {
            try { 
                out.writeObject(msg); 
                out.flush(); 
            } catch (IOException e) { 
                e.printStackTrace(); 
            }
        }
    }
}