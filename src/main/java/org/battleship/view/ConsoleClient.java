package org.battleship.view;

import org.battleship.network.Message;
import org.battleship.model.CellState;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Scanner;

public class ConsoleClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private String playerName;

    private final int[][] myBoard = new int[10][10];
    private final int[][] enemyBoard = new int[10][10];

    private boolean isMyTurn = false;
    private boolean gameStarted = false;
    private final Object printLock = new Object();

    public void start() {
        Scanner scanner = new Scanner(System.in);
        System.out.println("МОРСКОЙ БОЙ");
        System.out.print("Введите ваш никнейм: ");
        playerName = scanner.nextLine().trim();
        if (playerName.isEmpty()) playerName = "Player" + (int)(Math.random() * 1000);

        System.out.print("IP-адрес сервера [127.0.0.1]: ");
        String ip = scanner.nextLine().trim();
        if (ip.isEmpty()) ip = "127.0.0.1";

        System.out.print("Порт [8000]: ");
        String portStr = scanner.nextLine().trim();
        int port = portStr.isEmpty() ? 8000 : Integer.parseInt(portStr);

        try {
            socket = new Socket(ip, port);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            Message connectMsg = new Message(Message.Type.CONNECT);
            connectMsg.playerName = playerName;
            out.writeObject(connectMsg);

            System.out.println("Подключено к серверу как: " + playerName);
            new Thread(this::listenToServer).start();
            mainMenu(scanner);
        } catch (Exception e) {
            System.out.println("Ошибка подключения: " + e.getMessage());
        }
    }

    private void mainMenu(Scanner scanner) {
        while (true) {
            if (gameStarted) {
                playGame(scanner);
                break;
            }

            System.out.println("\nГЛАВНОЕ МЕНЮ");
            System.out.println("1. Создать новую игру");
            System.out.println("2. Присоединиться к игре");
            System.out.println("3. Просмотр статистики");
            System.out.println("4. Выход");
            System.out.print("Ваш выбор: ");

            String choice = scanner.nextLine().trim();

            try {
                if (choice.equals("1")) {
                    System.out.print("Название комнаты [Room1]: ");
                    String room = scanner.nextLine().trim();
                    if (room.isEmpty()) room = "Room1";

                    Message msg = new Message(Message.Type.CREATE_ROOM);
                    msg.roomName = room;
                    msg.playerName = playerName;
                    out.writeObject(msg);
                    out.writeObject(new Message(Message.Type.READY_TO_PLAY));

                    System.out.println("Комната создана. Ожидание второго игрока и начала игры...");
                    waitForGameStart();
                } else if (choice.equals("2")) {
                    System.out.print("Название комнаты [Room1]: ");
                    String room = scanner.nextLine().trim();
                    if (room.isEmpty()) room = "Room1";

                    Message msg = new Message(Message.Type.JOIN_ROOM);
                    msg.roomName = room;
                    msg.playerName = playerName;
                    out.writeObject(msg);
                    out.writeObject(new Message(Message.Type.READY_TO_PLAY));

                    System.out.println("Запрос отправлен. Ожидание начала игры...");
                    waitForGameStart();
                } else if (choice.equals("3")) {
                    out.writeObject(new Message(Message.Type.GET_STATS));
                } else if (choice.equals("4")) {
                    System.out.println("До свидания!"); System.exit(0);
                } else {
                    System.out.println("Неверный ввод.");
                }
            } catch (Exception e) {
                System.out.println("Ошибка: " + e.getMessage());
            }
        }
    }

    private void playGame(Scanner scanner) {
        while (gameStarted) {
            if (!isMyTurn) {
                System.out.println("\nОжидание хода противника...");
                try { Thread.sleep(1000); } catch (InterruptedException e) { }
                continue;
            }
            
            synchronized (printLock) {
                System.out.println("\nВАШ ХОД");
                printBoard("Ваше поле", myBoard, true);
                printBoard("Поле противника", enemyBoard, false);
            }

            System.out.print("\nВведите координаты выстрела (например, A5): ");
            String input = scanner.nextLine().trim().toUpperCase();
            if (input.isEmpty()) continue;

            char letter = input.charAt(0);
            String letters = "ABCDEFGHIJ";
            int col = letters.indexOf(letter);
            if (col == -1) { System.out.println("Неверная буква. Используйте A-J."); continue; }

            int row;
            try { row = Integer.parseInt(input.substring(1)) - 1; } 
            catch (NumberFormatException e) { System.out.println("Неверный номер строки."); continue; }

            if (row < 0 || row > 9) { System.out.println("Номер строки должен быть от 1 до 10."); continue; }

            synchronized (this) { isMyTurn = false; }
            try {
                Message shootMsg = new Message(Message.Type.SHOOT);
                shootMsg.row = row; shootMsg.col = col;
                out.writeObject(shootMsg);
            } catch (Exception e) { System.out.println("Ошибка отправки: " + e.getMessage()); }
        }
    }

    private void listenToServer() {
        try {
            while (true) {
                Message msg = (Message) in.readObject();
                handleMessage(msg);
            }
        } catch (Exception e) {
            synchronized (printLock) { System.out.println("\nСоединение разорвано."); }
            System.exit(0);
        }
    }

    private void handleMessage(Message msg) {
        synchronized (printLock) {
            if (msg.type == Message.Type.LOG) {
                System.out.println("[Сервер] " + msg.text);
            } else if (msg.type == Message.Type.BOARD_UPDATED) {
                if (msg.myBoardState != null) {
                    for (int i = 0; i < 10; i++) {
                        for (int j = 0; j < 10; j++) {
                            myBoard[i][j] = (msg.myBoardState[i][j] == CellState.SHIP) ? 1 : 0;
                        }
                    }
                }
            } else if (msg.type == Message.Type.START_GAME) {
                synchronized (this) {
                    gameStarted = true;
                    isMyTurn = msg.nextTurnPlayer != null && msg.nextTurnPlayer.equals(playerName);
                    this.notifyAll();
                }
                System.out.println("\nИГРА НАЧАЛАСЬ!");
                System.out.println(isMyTurn ? "ВАШ ХОД ПЕРВЫМ!" : "Ход противника.");
                System.out.println("\n");
            } else if (msg.type == Message.Type.SHOOT_RESULT) {
                boolean isMyShot = msg.shooterName.equals(playerName);
                int[][] targetBoard = isMyShot ? enemyBoard : myBoard;

                if (msg.result == 1) targetBoard[msg.row][msg.col] = 2;
                else if (msg.result == 2) targetBoard[msg.row][msg.col] = 3;
                else if (msg.result == 3) {
                    targetBoard[msg.row][msg.col] = 4;
                    if (msg.sunkRows != null) {
                        for (int i = 0; i < msg.sunkRows.length; i++) {
                            markAround(targetBoard, msg.sunkRows[i], msg.sunkCols[i]);
                        }
                    }
                }
                System.out.println("\n" + msg.text);
                isMyTurn = msg.nextTurnPlayer != null && msg.nextTurnPlayer.equals(playerName);
            } else if (msg.type == Message.Type.GAME_OVER) {
                System.out.println("\n" + msg.text + "\n");
                gameStarted = false;
            } else if (msg.type == Message.Type.STATS) {
                System.out.println("\nСТАТИСТИКА ИГР\n");
                System.out.print(msg.text + "\n");
            }
        }
    }

    private void markAround(int[][] board, int r, int c) {
        for (int i = Math.max(0, r - 1); i <= Math.min(9, r + 1); i++) {
            for (int j = Math.max(0, c - 1); j <= Math.min(9, c + 1); j++) {
                if (board[i][j] == 0) board[i][j] = 2;
            }
        }
    }

    private void printBoard(String title, int[][] board, boolean showShips) {
        System.out.println("\n" + title + ":");
        System.out.print("   ");
        for (char c : "ABCDEFGHIJ".toCharArray()) System.out.print(" " + c + " ");
        System.out.println();
        for (int i = 0; i < 10; i++) {
            System.out.printf("%2d ", i + 1);
            for (int j = 0; j < 10; j++) {
                String symbol;
                switch (board[i][j]) {
                    case 0: symbol = "."; break;
                    case 1: symbol = showShips ? "#" : "."; break;
                    case 2: symbol = "o"; break;
                    case 3: symbol = "X"; break;
                    case 4: symbol = "X"; break;
                    default: symbol = "?";
                }
                System.out.print(" " + symbol + " ");
            }
            System.out.println();
        }
    }

    private void waitForGameStart() {
        synchronized (this) {
            while (!gameStarted) {
                try {
                    this.wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public static void main(String[] args) { new ConsoleClient().start(); }
}