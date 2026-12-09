package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class BoardPerspectiveTest {
    @Test public void mapsRectangleCornersAndCenter() {
        float[] corners = {100, 100, 900, 100, 900, 900, 100, 900};
        assertArrayEquals(new float[]{100, 100}, BoardPerspective.map(corners, 0, 0), 0.01f);
        assertArrayEquals(new float[]{900, 900}, BoardPerspective.map(corners, 1, 1), 0.01f);
        assertArrayEquals(new float[]{500, 500}, BoardPerspective.map(corners, 0.5f, 0.5f), 0.01f);
    }

    @Test public void mapsPerspectiveQuadrilateral() {
        float[] corners = {180, 100, 820, 150, 980, 900, 40, 860};
        float[] topLeft = BoardPerspective.map(corners, 0, 0);
        float[] bottomRight = BoardPerspective.map(corners, 1, 1);
        assertArrayEquals(new float[]{180, 100}, topLeft, 0.01f);
        assertArrayEquals(new float[]{980, 900}, bottomRight, 0.01f);
        assertNotNull(BoardPerspective.map(corners, 0.5f, 0.5f));
    }

    @Test public void rejectsConcaveQuadrilateral() {
        float[] corners = {100, 100, 900, 100, 300, 300, 100, 900};
        assertFalse(BoardPerspective.isValid(corners, 1000, 1000));
    }

    @Test public void rejectsPointsOutsideScreen() {
        float[] corners = {-1, 100, 900, 100, 900, 900, 100, 900};
        assertFalse(BoardPerspective.isValid(corners, 1000, 1000));
    }
}
