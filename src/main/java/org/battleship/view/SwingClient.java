package org.battleship.view;

import org.battleship.network.Message;
import org.battleship.model.CellState;
import org.battleship.controller.ClientController;

import javax.swing.*;
import java.awt.*;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class SwingClient extends JFrame {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private String playerName;

    private CardLayout cardLayout;
    private JPanel mainPanel;
    private JPanel lobbyPanel;
    private JPanel gamePanel;

    private JTextField ipField, portField, nameField, roomField;
    private JTextArea lobbyLog;
    private JTextArea roomsArea;

    private JButton[][] myGrid;
    private JButton[][] enemyGrid;
    private JTextArea gameLog;
    
    private JButton shuffleBtn;
    private JButton readyBtn;
    
    private ClientController controller;
    
    private boolean isMyTurn = false;
    private boolean isGameActive = false;
    private final Color SEA_COLOR = new Color(135, 206, 235);

    public SwingClient() {
        super("Морской бой");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(950, 700);
        setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);
        
        createLobbyPanel();
        createGamePanel();
        
        mainPanel.add(lobbyPanel, "LOBBY");
        mainPanel.add(gamePanel, "GAME");
        add(mainPanel, BorderLayout.CENTER);
        setVisible(true);
        cardLayout.show(mainPanel, "LOBBY");
    }

    private void createLobbyPanel() {
        lobbyPanel = new JPanel(new BorderLayout(10, 10));
        lobbyPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JPanel formPanel = new JPanel(new GridLayout(4, 2, 10, 10));
        formPanel.add(new JLabel("IP-адрес сервера:")); ipField = new JTextField("127.0.0.1"); formPanel.add(ipField);
        formPanel.add(new JLabel("Порт:")); portField = new JTextField("8000"); formPanel.add(portField);
        formPanel.add(new JLabel("Ваш никнейм:")); nameField = new JTextField("Player" + (int)(Math.random() * 1000)); formPanel.add(nameField);
        formPanel.add(new JLabel("Название комнаты:")); roomField = new JTextField("Room1"); formPanel.add(roomField);
        lobbyPanel.add(formPanel, BorderLayout.NORTH);

        roomsArea = new JTextArea(); roomsArea.setEditable(false); roomsArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        roomsArea.setText("Нажмите 'Обновить список' после подключения");
        lobbyPanel.add(new JScrollPane(roomsArea), BorderLayout.WEST);

        lobbyLog = new JTextArea(); lobbyLog.setEditable(false);
        lobbyLog.append("Добро пожаловать! Введите данные и нажмите 'Подключиться'.\n");
        lobbyPanel.add(new JScrollPane(lobbyLog), BorderLayout.CENTER);

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton connectBtn = new JButton("Подключиться");
        JButton refreshRoomsBtn = new JButton("Обновить список комнат");
        JButton createBtn = new JButton("Создать игру");
        JButton joinBtn = new JButton("Присоединиться");
        JButton statsBtn = new JButton("Статистика");
        
        refreshRoomsBtn.setEnabled(false); createBtn.setEnabled(false); joinBtn.setEnabled(false); statsBtn.setEnabled(false);

        connectBtn.addActionListener(e -> connectToServer(refreshRoomsBtn, createBtn, joinBtn, statsBtn));
        refreshRoomsBtn.addActionListener(e -> {
            try { roomsArea.setText("Загрузка...\n"); out.writeObject(new Message(Message.Type.GET_ROOMS)); } 
            catch (Exception ex) { ex.printStackTrace(); }
        });
        createBtn.addActionListener(e -> sendRoomRequest(Message.Type.CREATE_ROOM));
        joinBtn.addActionListener(e -> {
            String room = JOptionPane.showInputDialog(this, "Введите название комнаты из списка:");
            if (room != null && !room.trim().isEmpty()) {
                Message msg = new Message(Message.Type.JOIN_ROOM); msg.roomName = room.trim(); msg.playerName = playerName;
                try { out.writeObject(msg); } catch (Exception ex) { ex.printStackTrace(); }
            }
        });
        statsBtn.addActionListener(e -> { try { out.writeObject(new Message(Message.Type.GET_STATS)); } catch (Exception ex) { ex.printStackTrace(); } });

        buttonsPanel.add(connectBtn); buttonsPanel.add(refreshRoomsBtn); buttonsPanel.add(createBtn); buttonsPanel.add(joinBtn); buttonsPanel.add(statsBtn);
        lobbyPanel.add(buttonsPanel, BorderLayout.SOUTH);
    }

    private void createGamePanel() {
        gamePanel = new JPanel(new BorderLayout());
        gameLog = new JTextArea(); gameLog.setEditable(false);
        gamePanel.add(new JScrollPane(gameLog), BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 20, 0));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        myGrid = createGrid(true); 
        enemyGrid = createGrid(false);
        
        centerPanel.add(createGridPanel("Ваше поле (Расстановка)", myGrid));
        centerPanel.add(createGridPanel("Поле противника (Туман войны)", enemyGrid));
        gamePanel.add(centerPanel, BorderLayout.CENTER);

        JPanel setupPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        setupPanel.setBorder(BorderFactory.createTitledBorder("Этап расстановки кораблей"));
        
        shuffleBtn = new JButton("Перемешать мои корабли");
        readyBtn = new JButton("Я готов к бою!");
        readyBtn.setForeground(Color.BLUE);
        readyBtn.setFont(readyBtn.getFont().deriveFont(Font.BOLD));

        shuffleBtn.addActionListener(e -> { 
            gameLog.append("Запрос новой расстановки...\n");
            controller.handleReshuffleAction();
        });

        readyBtn.addActionListener(e -> { 
            readyBtn.setEnabled(false);
            shuffleBtn.setEnabled(false);
            gameLog.append("Вы подтвердили готовность. Ожидание второго игрока...\n");
            controller.handleReadyAction();
        });

        setupPanel.add(shuffleBtn);
        setupPanel.add(readyBtn);
        gamePanel.add(setupPanel, BorderLayout.SOUTH);
    }

    private void connectToServer(JButton refreshBtn, JButton createBtn, JButton joinBtn, JButton statsBtn) {
        try {
            playerName = nameField.getText().trim();
            if (playerName.isEmpty()) playerName = "Unknown";
            socket = new Socket(ipField.getText().trim(), Integer.parseInt(portField.getText().trim()));
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            this.controller = new ClientController(out);

            Message connectMsg = new Message(Message.Type.CONNECT);
            connectMsg.playerName = playerName;
            out.writeObject(connectMsg);

            lobbyLog.append("Подключено к серверу как: " + playerName + "\n");
            refreshBtn.setEnabled(true); createBtn.setEnabled(true); joinBtn.setEnabled(true); statsBtn.setEnabled(true);
            out.writeObject(new Message(Message.Type.GET_ROOMS));
            new Thread(this::listenToServer).start();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Ошибка подключения: " + e.getMessage());
        }
    }

    private void sendRoomRequest(Message.Type type) {
        try {
            String roomName = roomField.getText().trim();
            if (roomName.isEmpty()) roomName = "Room1";
            Message msg = new Message(type); msg.roomName = roomName; msg.playerName = playerName;
            out.writeObject(msg);
            lobbyLog.append("Запрос отправлен: " + (type == Message.Type.CREATE_ROOM ? "Создание" : "Присоединение") + " комнаты '" + roomName + "'\n");
            cardLayout.show(mainPanel, "GAME");
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void listenToServer() {
        try {
            while (true) {
                Message msg = (Message) in.readObject();
                SwingUtilities.invokeLater(() -> handleMessage(msg));
            }
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> lobbyLog.append("Соединение разорвано.\n"));
        }
    }

    private void handleMessage(Message msg) {
        if (msg.type == Message.Type.LOG) {
            lobbyLog.append(msg.text + "\n");
            if (isGameActive) gameLog.append(msg.text + "\n");
        } 
        else if (msg.type == Message.Type.ROOM_LIST) {
            if (roomsArea != null) roomsArea.setText(msg.text.isEmpty() ? "Нет доступных комнат." : msg.text);
        } 
        else if (msg.type == Message.Type.BOARD_UPDATED) {
            if (msg.myBoardState != null) {
                cardLayout.show(mainPanel, "GAME");
                for (int i = 0; i < 10; i++) {
                    for (int j = 0; j < 10; j++) {
                        JButton btn = myGrid[i][j];
                        if (msg.myBoardState[i][j] == CellState.SHIP) {
                            btn.setBackground(Color.GRAY); 
                            btn.setText("");
                        } else {
                            btn.setBackground(SEA_COLOR);
                            btn.setText("");
                        }
                        btn.setEnabled(true);
                    }
                }
                gameLog.append("Поле сгенерировано. Нажмите 'Перемешать' или 'Я готов'.\n");
            }
        }
        else if (msg.type == Message.Type.START_GAME) {
            isGameActive = true;
            isMyTurn = msg.nextTurnPlayer != null && msg.nextTurnPlayer.equals(playerName);
            gameLog.append("\nИГРА НАЧАЛАСЬ!\n");
            gameLog.append((isMyTurn ? "ВАШ ХОД ПЕРВЫМ!" : "Ход противника.") + "\n");
        } 
        else if (msg.type == Message.Type.SHOOT_RESULT) {
            boolean isMyShot = msg.shooterName.equals(playerName);
            JButton[][] targetGrid = isMyShot ? enemyGrid : myGrid;
            updateGrid(targetGrid, msg.row, msg.col, msg.result, msg.sunkRows, msg.sunkCols);
            gameLog.append(msg.text + "\n");
            isMyTurn = msg.nextTurnPlayer != null && msg.nextTurnPlayer.equals(playerName);
            gameLog.append(isMyTurn ? "Ваш ход!\n" : "Ход противника...\n");
        } 
        else if (msg.type == Message.Type.GAME_OVER) {
            gameLog.append(msg.text + "\n");
            isMyTurn = false; isGameActive = false;
            JOptionPane.showMessageDialog(this, msg.text, "Игра окончена", JOptionPane.INFORMATION_MESSAGE);
            cardLayout.show(mainPanel, "LOBBY");
        } 
        else if (msg.type == Message.Type.STATS) {
            JTextArea textArea = new JTextArea(msg.text); textArea.setEditable(false); textArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
            JOptionPane.showMessageDialog(this, new JScrollPane(textArea), "Топ-10 игроков", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void updateGrid(JButton[][] grid, int r, int c, int result, int[] sunkRows, int[] sunkCols) {
        JButton btn = grid[r][c];
        
        if (result == 1) {
            btn.setBackground(Color.LIGHT_GRAY);
            btn.setText("•");
            btn.setForeground(Color.BLACK);
            btn.setEnabled(false);
        } else if (result == 2 || result == 3) {
            animateExplosion(btn);
        }

        if (result == 3 && sunkRows != null) {
            for (int i = 0; i < sunkRows.length; i++) {
                markAroundGrid(grid, sunkRows[i], sunkCols[i]);
            }
        }
    }

    private void animateExplosion(JButton btn) {
        btn.setEnabled(false);
        
        btn.setBackground(Color.YELLOW);
        btn.setText("*");
        btn.setForeground(Color.BLACK);
        
        Timer timer1 = new Timer(300, e -> {
            btn.setBackground(Color.ORANGE);
            btn.setText("+");
            
            Timer timer2 = new Timer(300, e2 -> {
                btn.setBackground(Color.RED);
                btn.setText("X");
                btn.setForeground(Color.WHITE);
                ((Timer) e2.getSource()).stop();
            });
            timer2.setRepeats(false);
            timer2.start();
            
            ((Timer) e.getSource()).stop();
        });
        timer1.setRepeats(false);
        timer1.start();
    }

    private void markAroundGrid(JButton[][] grid, int r, int c) {
        for (int i = Math.max(0, r - 1); i <= Math.min(9, r + 1); i++) {
            for (int j = Math.max(0, c - 1); j <= Math.min(9, c + 1); j++) {
                JButton btn = grid[i][j];
                if (btn.getBackground().equals(SEA_COLOR)) {
                    btn.setBackground(Color.LIGHT_GRAY);
                    btn.setText("•");
                    btn.setForeground(Color.BLACK);
                    btn.setEnabled(false);
                }
            }
        }
    }

    private JButton[][] createGrid(boolean isMine) {
        JButton[][] grid = new JButton[10][10];
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                grid[i][j] = new JButton();
                grid[i][j].setBackground(SEA_COLOR);
                final int r = i, col = j;
                grid[i][j].addActionListener(e -> {
                    if (!isMine && isGameActive && isMyTurn) {
                        controller.handleShootAction(r, col);
                        grid[r][col].setEnabled(false);
                    }
                });
            }
        }
        return grid;
    }

    private JPanel createGridPanel(String title, JButton[][] grid) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JLabel(title, SwingConstants.CENTER), BorderLayout.NORTH);
        JPanel gridPanel = new JPanel(new GridLayout(11, 11));
        gridPanel.add(new JLabel(""));
        String letters = "АБВГДЕЖЗИК";
        for (char c : letters.toCharArray()) gridPanel.add(new JLabel(String.valueOf(c), SwingConstants.CENTER));
        for (int i = 0; i < 10; i++) {
            gridPanel.add(new JLabel(String.valueOf(i + 1), SwingConstants.CENTER));
            for (int j = 0; j < 10; j++) gridPanel.add(grid[i][j]);
        }
        panel.add(gridPanel, BorderLayout.CENTER);
        return panel;
    }

    public static void main(String[] args) { SwingUtilities.invokeLater(SwingClient::new); }
}