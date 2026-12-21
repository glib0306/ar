package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.aaris.agro.AgroCalc;

import org.junit.Test;

public class AgroCalcTest {
    @Test
    public void tomatoDensity() {
        // 120 cm x 45 cm = 0.54 m^2 per plant -> 18,518 plants/ha
        assertEquals(18_518.5, AgroCalc.plantsPerHectare(120, 45), 0.1);
        assertEquals(1_851, AgroCalc.plantCount(1_000, 120, 45));
    }

    @Test
    public void invalidSpacingGivesZero() {
        assertEquals(0, AgroCalc.plantsPerHectare(0, 45), 0);
        assertEquals(0, AgroCalc.rowCount(100, -5));
    }

    @Test
    public void irrigationVolumeAndRunTime() {
        // 1,000 m^2 x 5 mm / 0.9 = 5,555.6 L; 500 emitters x 2 L/h = 1,000 L/h -> 5.56 h
        double vol = AgroCalc.dailyVolumeL(1_000, 5, 0.9);
        assertEquals(5_555.6, vol, 0.1);
        assertEquals(5.56, AgroCalc.runTimeHours(vol, AgroCalc.systemFlowLph(500, 2)), 0.01);
        assertTrue(Double.isNaN(AgroCalc.runTimeHours(vol, 0)));
    }
}
