package com.aaris.gis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GeoProjectorTest {
    private static final int W = 1080;
    private static final int H = 1920;
    private static final double F = 1000;

    /**
     * Device-to-world matrix (row-major) for a phone held upright in portrait, camera facing the
     * given compass heading. Columns are the device axes in world (east, north, up) coordinates.
     */
    private static float[] upright(double headingDeg) {
        double h = Math.toRadians(headingDeg);
        double[] x = {Math.cos(h), -Math.sin(h), 0};          // device X: to the right of the view
        double[] y = {0, 0, 1};                               // device Y: up
        double[] z = {-Math.sin(h), -Math.cos(h), 0};         // device Z: out of the screen, behind the camera
        return new float[]{
                (float) x[0], (float) y[0], (float) z[0],
                (float) x[1], (float) y[1], (float) z[1],
                (float) x[2], (float) y[2], (float) z[2]};
    }

    private static GeoProjector facing(double headingDeg, double offsetDeg) {
        GeoProjector p = new GeoProjector();
        p.set(upright(headingDeg), F, W, H, offsetDeg);
        return p;
    }

    @Test
    public void pointAheadIsInTheCentre() {
        double[] s = facing(0, 0).project(0, 10, 0);
        assertNotNull(s);
        assertEquals(W / 2.0, s[0], 1e-3);
        assertEquals(H / 2.0, s[1], 1e-3);
        assertEquals(10, s[2], 1e-3);
    }

    @Test
    public void pointToTheEastIsOnTheRightWhenFacingNorth() {
        double[] s = facing(0, 0).project(1, 10, 0);   // 1 m right at 10 m: 100 px at f = 1000 px
        assertEquals(W / 2.0 + 100, s[0], 1e-3);
    }

    @Test
    public void groundIsBelowTheCentre() {
        double[] s = facing(0, 0).project(0, 10, -1.5);
        assertEquals(H / 2.0 + 150, s[1], 1e-3);
    }

    @Test
    public void facingEastSeesEastAhead() {
        GeoProjector p = facing(90, 0);
        double[] s = p.project(20, 0, 0);
        assertEquals(W / 2.0, s[0], 1e-3);
        assertNull(p.project(-20, 0, 0));        // west is behind
        assertEquals(90, p.headingDeg(), 1e-3);
        assertEquals(0, p.pitchDeg(), 1e-3);
    }

    @Test
    public void headingOffsetCorrectsALowCompass() {
        // The compass reads 80° while the phone really faces east: an offset of +10° fixes it.
        GeoProjector p = facing(80, 10);
        assertEquals(90, p.headingDeg(), 1e-3);
        double[] s = p.project(20, 0, 0);
        assertEquals(W / 2.0, s[0], 1e-3);
    }

    @Test
    public void segmentIsClippedBehindTheCamera() {
        GeoProjector p = facing(0, 0);
        // From 10 m behind to 10 m ahead, 1.5 m below eye level: starts at the near plane.
        double[] seg = p.segment(new double[]{0, -10, -1.5}, new double[]{0, 10, -1.5});
        assertNotNull(seg);
        assertEquals(H / 2.0 + 1.5 / GeoProjector.NEAR * F, seg[1], 1e-3);
        assertEquals(H / 2.0 + 150, seg[3], 1e-3);
        assertNull(p.segment(new double[]{0, -10, 0}, new double[]{0, -1, 0}));
    }

    @Test
    public void enuAndBearing() {
        LocalFrame f = new LocalFrame(-1.28, 36.82);
        double[] p = GeoProjector.enu(f, -1.28 + 100 / 110_540.0, 36.82, 0);   // 100 m north
        assertEquals(0, p[0], 1e-3);
        assertEquals(100, p[1], 1e-3);
        assertEquals(0, GeoProjector.bearingDeg(0, 100), 1e-9);
        assertEquals(270, GeoProjector.bearingDeg(-5, 0), 1e-9);
        assertEquals("SW", GeoProjector.compass(225));
        assertEquals("N", GeoProjector.compass(359));
    }

    @Test
    public void focalLengthForAFilledView() {
        // 4.25 mm lens, 4.8 × 6.4 mm sensor, 1080 × 1920 view: the image is scaled to 1440 px wide.
        double f = GeoProjector.focalPx(4.25, 4.8, 6.4, 1080, 1920);
        assertEquals(4.25 * 1440 / 4.8, f, 1e-3);
        assertTrue(f > 1000);
    }
}
