package org.battleship.controller;

import org.battleship.network.Message;
import java.io.ObjectOutputStream;

public class ClientController {
    private final ObjectOutputStream out;

    public ClientController(ObjectOutputStream out) {
        this.out = out;
    }

    public void handleShootAction(int row, int col) {
        try {
            Message msg = new Message(Message.Type.SHOOT);
            msg.row = row;
            msg.col = col;
            out.writeObject(msg);
        } catch (Exception e) {
            System.err.println("Ошибка отправки выстрела: " + e.getMessage());
        }
    }

    public void handleReadyAction() {
        try {
            out.writeObject(new Message(Message.Type.READY_TO_PLAY));
        } catch (Exception e) {
            System.err.println("Ошибка отправки готовности: " + e.getMessage());
        }
    }

    public void handleReshuffleAction() {
        try {
            out.writeObject(new Message(Message.Type.RESHUFFLE_BOARD));
        } catch (Exception e) {
            System.err.println("Ошибка запроса перемешивания: " + e.getMessage());
        }
    }
}