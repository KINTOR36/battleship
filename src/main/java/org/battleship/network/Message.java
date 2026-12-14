package org.battleship.network;

import org.battleship.model.CellState;
import java.io.Serializable;

public class Message implements Serializable {
    public enum Type { 
        CONNECT, CREATE_ROOM, JOIN_ROOM, START_GAME, SHOOT, SHOOT_RESULT, GAME_OVER, LOG, 
        GET_STATS, STATS, GET_ROOMS, ROOM_LIST, RESHUFFLE_BOARD, BOARD_UPDATED, READY_TO_PLAY 
    }
    
    public Type type;
    public String roomName;
    public String playerName;
    public int row = -1, col = -1;
    public int result; 
    public String text; 
    public String shooterName;
    public String nextTurnPlayer;
    public int[] sunkRows;
    public int[] sunkCols;
    public CellState[][] myBoardState; 
    
    public Message(Type type) { this.type = type; }
    public Message(Type type, String text) { this.type = type; this.text = text; }
}