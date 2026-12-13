package org.battleship.model;

public class Cell {
    private boolean hasShip;
    private boolean isHit;
    private Ship ship;

    public Cell() {
        this.hasShip = false;
        this.isHit = false;
        this.ship = null;
    }

    public boolean hasShip() { return hasShip; }
    
    public void setShip(Ship ship) {
        this.hasShip = true;
        this.ship = ship;
    }
    
    public boolean isHit() { return isHit; }
    
    public void setHit() { 
        this.isHit = true; 
    }
    
    public Ship getShip() { return ship; }
}