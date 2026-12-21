package com.aaris.vision;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LeafAnalyzerTest {
    /** OpenCV HSV (hue 0–179) of an RGB colour, as cvtColor computes it. */
    private static int[] hsv(int r, int g, int b) {
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        int s = max == 0 ? 0 : Math.round(255f * (max - min) / max);
        float h;
        if (max == min) {
            h = 0;
        } else if (max == r) {
            h = 60f * (g - b) / (max - min);
        } else if (max == g) {
            h = 120 + 60f * (b - r) / (max - min);
        } else {
            h = 240 + 60f * (r - g) / (max - min);
        }
        if (h < 0) {
            h += 360;
        }
        return new int[]{Math.round(h / 2), s, max};
    }

    private static boolean green(int r, int g, int b) {
        int[] c = hsv(r, g, b);
        return LeafAnalyzer.isGreen(c[0], c[1], c[2]);
    }

    private static boolean spot(int r, int g, int b) {
        int[] c = hsv(r, g, b);
        return LeafAnalyzer.isSpot(c[0], c[1], c[2]);
    }

    @Test
    public void leafGreenIsTissueNotSpot() {
        assertTrue(green(60, 140, 50));
        assertTrue(green(90, 160, 70));
        assertFalse(spot(60, 140, 50));
    }

    @Test
    public void brownAndYellowLesionsAreSpots() {
        assertTrue(spot(120, 80, 40));     // brown lesion
        assertTrue(spot(200, 180, 60));    // yellow chlorosis
        assertTrue(spot(150, 40, 40));     // reddish
        assertFalse(green(120, 80, 40));
    }

    @Test
    public void paleVeinsGlareAndShadowAreNeither() {
        assertFalse(spot(215, 220, 200));  // pale midrib or glare: little colour
        assertFalse(spot(20, 18, 15));     // deep shadow
        assertFalse(spot(200, 200, 195));  // grey background
        assertFalse(green(200, 200, 195));
    }

    @Test
    public void severityWording() {
        assertTrue(LeafAnalyzer.severityHint(0.1).startsWith("Little"));
        assertTrue(LeafAnalyzer.severityHint(0.4).startsWith("Light"));
        assertTrue(LeafAnalyzer.severityHint(3).startsWith("Light"));
        assertTrue(LeafAnalyzer.severityHint(12).startsWith("Moderate"));
        assertTrue(LeafAnalyzer.severityHint(40).startsWith("Severe"));
    }
}
