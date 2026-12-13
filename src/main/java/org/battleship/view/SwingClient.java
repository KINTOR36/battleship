package org.battleship.view;

import org.battleship.model.Board;
import org.battleship.model.CellState;
import org.battleship.network.Message;

import javax.swing.*;
import java.awt.*;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class SwingClient extends JFrame {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    
    private JButton[][] myGrid;
    private JButton[][] enemyGrid;
    private JTextArea logArea;
    private boolean isMyTurn = false;
    private String playerName;

    public SwingClient() {
        super("Морской бой (Клиент)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLayout(new BorderLayout());
        connectToServer();

        logArea = new JTextArea();
        logArea.setEditable(false);
        add(new JScrollPane(logArea), BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 20, 0));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        myGrid = createGrid(true);
        enemyGrid = createGrid(false);

        centerPanel.add(createGridPanel("Ваше поле", myGrid));
        centerPanel.add(createGridPanel("Поле противника", enemyGrid));
        add(centerPanel, BorderLayout.CENTER);

        new Thread(this::listenToServer).start();

        setVisible(true);
    }

    private void connectToServer() {
        try {
            String defaultName = "Player" + (int)(Math.random() * 1000);
            String inputName = JOptionPane.showInputDialog(this, "Введите ваш никнейм:", defaultName);
            
            if (inputName == null || inputName.trim().isEmpty()) {
                inputName = defaultName;
            }
            this.playerName = inputName.trim();

            socket = new Socket("127.0.0.1", 8000);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());
            
            Message connectMsg = new Message(Message.Type.CONNECT);
            connectMsg.playerName = this.playerName;
            out.writeObject(connectMsg);
            
            log("Подключено к серверу как: " + this.playerName);
            
            Message createMsg = new Message(Message.Type.CREATE_ROOM);
            createMsg.roomName = "Room1";
            createMsg.playerName = this.playerName;
            out.writeObject(createMsg);
            
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Ошибка подключения к серверу: " + e.getMessage());
            System.exit(1);
        }
    }

    private void listenToServer() {
        try {
            while (true) {
                Message msg = (Message) in.readObject();
                SwingUtilities.invokeLater(() -> handleMessage(msg));
            }
        } catch (Exception e) {
            log("Соединение разорвано");
        }
    }

    private void handleMessage(Message msg) {
        if (msg.type == Message.Type.LOG) {
            log(msg.text);
        } else if (msg.type == Message.Type.START_GAME) {
            log("Игра началась! Ваш ход.");
            isMyTurn = true;
        } else if (msg.type == Message.Type.SHOOT_RESULT) {
            updateEnemyGrid(msg.row, msg.col, msg.result);
            log(msg.text);
            if (msg.result == 1) {
                isMyTurn = false;
                log("Ход противника...");
            } else {
                isMyTurn = true;
                log("Стреляйте еще!");
            }
        } else if (msg.type == Message.Type.GAME_OVER) {
            log(msg.text);
            isMyTurn = false;
            JOptionPane.showMessageDialog(this, msg.text);
        }
    }

    private void updateEnemyGrid(int r, int c, int result) {
        JButton btn = enemyGrid[r][c];
        if (result == 1) {
            btn.setBackground(Color.WHITE);
            btn.setText("•");
        } else if (result == 2 || result == 3) {
            btn.setBackground(Color.RED);
            btn.setText("X");
        }
        btn.setEnabled(false);
    }

    private JButton[][] createGrid(boolean isMine) {
        JButton[][] grid = new JButton[10][10];
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                grid[i][j] = new JButton();
                grid[i][j].setBackground(Color.CYAN);
                final int r = i, c = j;
                grid[i][j].addActionListener(e -> {
                    if (!isMine && isMyTurn) {
                        try {
                            Message shootMsg = new Message(Message.Type.SHOOT);
                            shootMsg.row = r;
                            shootMsg.col = c;
                            out.writeObject(shootMsg);
                            grid[r][c].setEnabled(false);
                        } catch (Exception ex) { ex.printStackTrace(); }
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
            for (int j = 0; j < 10; j++) {
                gridPanel.add(grid[i][j]);
            }
        }
        panel.add(gridPanel, BorderLayout.CENTER);
        return panel;
    }

    private void log(String text) {
        logArea.append(text + "\n");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(SwingClient::new);
    }
}