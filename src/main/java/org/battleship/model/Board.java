package org.battleship.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Board {
    public static final int SIZE = 10;
    private final Cell[][] cells;
    private final List<Ship> ships;
    private int shipsLeft;

    public Board() {
        cells = new Cell[SIZE][SIZE];
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                cells[i][j] = new Cell();
            }
        }
        ships = new ArrayList<>();
        placeShipsRandomly();
    }

    public Cell getCell(int r, int c) { return cells[r][c]; }
    public int getShipsLeft() { return shipsLeft; }

    public int shoot(int r, int c) {
        Cell cell = cells[r][c];
        
        if (cell.isHit()) {
            return 0;
        }

        cell.setHit();

        if (cell.hasShip()) {
            Ship ship = cell.getShip();
            ship.hit();
            
            if (ship.isSunk()) {
                markSunkShipAround(ship);
                shipsLeft--;
                return 3;
            }
            return 2;
        } else {
            return 1;
        }
    }

    private void placeShipsRandomly() {
        int[] sizes = {4, 3, 3, 2, 2, 2, 1, 1, 1, 1};
        Random rand = new Random();
        shipsLeft = sizes.length;

        for (int size : sizes) {
            boolean placed = false;
            while (!placed) {
                int r = rand.nextInt(SIZE);
                int c = rand.nextInt(SIZE);
                boolean horiz = rand.nextBoolean();
                
                if (canPlace(r, c, size, horiz)) {
                    Ship newShip = new Ship(size);
                    for (int i = 0; i < size; i++) {
                        if (horiz) {
                            cells[r][c + i].setShip(newShip);
                        } else {
                            cells[r + i][c].setShip(newShip);
                        }
                    }
                    ships.add(newShip);
                    placed = true;
                }
            }
        }
    }

    private boolean canPlace(int r, int c, int size, boolean horiz) {
        if (horiz && c + size > SIZE) return false;
        if (!horiz && r + size > SIZE) return false;

        int startR = Math.max(0, r - 1);
        int endR = Math.min(SIZE - 1, (horiz ? r : r + size - 1) + 1);
        int startC = Math.max(0, c - 1);
        int endC = Math.min(SIZE - 1, (horiz ? c + size - 1 : c) + 1);

        for (int i = startR; i <= endR; i++) {
            for (int j = startC; j <= endC; j++) {
                if (cells[i][j].hasShip()) {
                    return false;
                }
            }
        }
        return true;
    }

    private void markSunkShipAround(Ship sunkShip) {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (cells[r][c].getShip() == sunkShip) {
                    markNeighborsAsMiss(r, c);
                }
            }
        }
    }

    private void markNeighborsAsMiss(int r, int c) {
        for (int i = Math.max(0, r - 1); i <= Math.min(SIZE - 1, r + 1); i++) {
            for (int j = Math.max(0, c - 1); j <= Math.min(SIZE - 1, c + 1); j++) {
                if (!cells[i][j].hasShip() && !cells[i][j].isHit()) {
                    cells[i][j].setHit();
                }
            }
        }
    }

    public java.util.List<int[]> getSunkShipCoordinates(int r, int c) {
        java.util.List<int[]> coords = new java.util.ArrayList<>();
        Ship ship = cells[r][c].getShip();
        if (ship == null) return coords;
        
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                if (cells[i][j].getShip() == ship) {
                    coords.add(new int[]{i, j});
                }
            }
        }
        return coords;
    }
}