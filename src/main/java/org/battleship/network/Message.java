package org.battleship.network;

import java.io.Serializable;

public class Message implements Serializable {
    public enum Type { CONNECT, CREATE_ROOM, JOIN_ROOM, START_GAME, SHOOT, SHOOT_RESULT, GAME_OVER, LOG }
    
    public Type type;
    public String roomName;
    public String playerName;
    public int row = -1, col = -1;
    public int result;
    public String text;

    public Message(Type type) { this.type = type; }
}