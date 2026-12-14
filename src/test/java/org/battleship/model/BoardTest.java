package org.battleship.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BoardTest {
    @Test
    public void testShotProcessing() {
        Board board = new Board();
        
        int firstShot = board.shoot(0, 0);
        assertTrue(firstShot == 1 || firstShot == 2 || firstShot == 3, 
                "Первый выстрел должен вернуть 1, 2 или 3. Получено: " + firstShot);

        int secondShot = board.shoot(0, 0);
        assertEquals(0, secondShot, "Повторный выстрел в ту же клетку должен вернуть 0 (уже стрелял)");
    }

    @Test
    public void testShipsDoNotTouch() {
        Board board = new Board();
        
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 10; c++) {
                if (board.getCell(r, c).hasShip()) {
                    Ship currentShip = board.getCell(r, c).getShip();
                    
                    for (int i = Math.max(0, r - 1); i <= Math.min(9, r + 1); i++) {
                        for (int j = Math.max(0, c - 1); j <= Math.min(9, c + 1); j++) {
                            if (i == r && j == c) continue;
                            
                            Cell neighbor = board.getCell(i, j);
                            if (neighbor.hasShip()) {
                                assertSame(currentShip, neighbor.getShip(), 
                                    "Разные корабли не должны касаться друг друга. Нарушение между (" + r + "," + c + ") и (" + i + "," + j + ")");
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    public void testMarkAroundSunkShip() {
        Board board = new Board();
        
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 10; c++) {
                int result = board.shoot(r, c);
                if (result == 3) {
                    for (int i = Math.max(0, r - 1); i <= Math.min(9, r + 1); i++) {
                        for (int j = Math.max(0, c - 1); j <= Math.min(9, c + 1); j++) {
                            assertTrue(board.getCell(i, j).isHit(), 
                                "Клетка вокруг убитого корабля (" + i + "," + j + ") должна быть помечена как обстрелянная");
                        }
                    }
                    return;
                }
            }
        }
        fail("Не удалось найти и потопить корабль для проверки обведения");
    }

    @Test
    public void testWinCondition() {
        Board board = new Board();
        assertEquals(10, board.getShipsLeft(), "В начале должно быть ровно 10 кораблей");
        
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 10; c++) {
                board.shoot(r, c);
            }
        }
        
        assertEquals(0, board.getShipsLeft(), "После обстрела всего поля все корабли должны быть потоплены");
    }
}