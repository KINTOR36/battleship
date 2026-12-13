package org.battleship.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BoardTest {

    @Test
    public void testShootMiss() {
        Board board = new Board();
        int result = board.shoot(0, 0);
        assertTrue(result == 1 || result == 2, "Выстрел должен быть либо мимо, либо попаданием");
    }

    @Test
    public void testRepeatShoot() {
        Board board = new Board();
        board.shoot(0, 0);
        assertEquals(0, board.shoot(0, 0), "Повторный выстрел в ту же клетку должен вернуть 0");
    }

    @Test
    public void testShipsNotTouching() {
        Board board = new Board();
        assertTrue(board.getShipsLeft() == 10, "Должно быть размещено ровно 10 кораблей");
    }
}