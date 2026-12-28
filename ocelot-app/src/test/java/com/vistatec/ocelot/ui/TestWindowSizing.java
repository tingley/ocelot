package com.vistatec.ocelot.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.awt.Rectangle;
import java.util.List;

import org.junit.Test;

public class TestWindowSizing {
    private static final Rectangle PRIMARY = new Rectangle(0, 0, 1920, 1040);
    private static final Rectangle RIGHT = new Rectangle(1920, 0, 2560, 1400);

    @Test
    public void keepsBoundsThatFit() {
        Rectangle saved = new Rectangle(100, 50, 1200, 800);
        assertEquals(saved, WindowSizing.placeOnScreens(saved, List.of(PRIMARY, RIGHT)));
        Rectangle onRight = new Rectangle(2000, 100, 1600, 1000);
        assertEquals(onRight, WindowSizing.placeOnScreens(onRight, List.of(PRIMARY, RIGHT)));
    }

    @Test
    public void movesOntoTheScreenItOverlapsMost() {
        // Mostly on the right screen, hanging off its bottom edge.
        Rectangle saved = new Rectangle(1800, 900, 1200, 800);
        assertEquals(new Rectangle(1920, 600, 1200, 800), WindowSizing.placeOnScreens(saved, List.of(PRIMARY, RIGHT)));
    }

    @Test
    public void shrinksToASmallerScreen() {
        Rectangle saved = new Rectangle(-10, -5, 2400, 1300);
        assertEquals(PRIMARY, WindowSizing.placeOnScreens(saved, List.of(PRIMARY)));
    }

    @Test
    public void centersOnThePrimaryWhenItsScreenIsGone() {
        Rectangle saved = new Rectangle(2000, 100, 1200, 800);
        assertEquals(new Rectangle(360, 120, 1200, 800), WindowSizing.placeOnScreens(saved, List.of(PRIMARY)));
    }

    @Test
    public void noScreensNoPlace() {
        assertNull(WindowSizing.placeOnScreens(new Rectangle(0, 0, 100, 100), List.of()));
    }
}
