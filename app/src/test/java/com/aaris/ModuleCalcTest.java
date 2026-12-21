package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.aaris.agro.ModuleCalc;

import org.junit.Test;

import java.util.List;

public class ModuleCalcTest {

    @Test
    public void gableGreenhouseGeometry() {
        ModuleCalc.Greenhouse g = ModuleCalc.greenhouse(false, 6, 12, 3, 4.5);
        assertEquals(72, g.floorM2, 1e-9);
        // Cross-section 6x3 + triangle 0.5*6*1.5 = 22.5 m², times 12 m.
        assertEquals(270, g.volumeM3, 1e-9);
        // Walls 72 + roof 12 * 2*hypot(3,1.5) + two ends 45.
        assertEquals(72 + 12 * 2 * Math.hypot(3, 1.5) + 45, g.coverM2, 1e-9);
        assertEquals(26.565, g.roofSlopeDeg, 1e-3);
    }

    @Test
    public void semicircularTunnelMatchesCircleFormulas() {
        ModuleCalc.Greenhouse g = ModuleCalc.greenhouse(true, 8, 10, 0, 4);
        double section = Math.PI * 16 / 2;
        assertEquals(section * 10, g.volumeM3, 1e-9);
        assertEquals(10 * Math.PI * 4 + 2 * section, g.coverM2, 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void ridgeBelowWallIsRejected() {
        ModuleCalc.greenhouse(false, 6, 12, 3, 2);
    }

    @Test
    public void plantCapacityUsesGrowingShare() {
        // 100 m² floor, 50 % growing = 50 m²; 1 m x 1 m spacing = 1 plant per m².
        assertEquals(50, ModuleCalc.plantCapacity(100, 50, 100, 100));
    }

    @Test
    public void verticalRack() {
        double area = ModuleCalc.verticalGrowArea(1.2, 0.6, 4);
        assertEquals(2.88, area, 1e-9);
        assertEquals(72, ModuleCalc.sitesOnGrid(2.88, 20)); // 25 sites per m²
        assertEquals(365.0 / 35, ModuleCalc.cyclesPerYear(35), 1e-9);
    }

    @Test
    public void flockFigures() {
        long alive = ModuleCalc.birdsAlive(1000, 30, 20);
        assertEquals(950, alive);
        assertEquals(80.0, ModuleCalc.layingRatePct(760, alive), 1e-9);
        // 7 days, 798 kg feed, 950 birds -> 120 g per bird per day.
        assertEquals(120.0, ModuleCalc.feedPerBirdG(798, 7, alive), 1e-9);
        assertTrue(Double.isNaN(ModuleCalc.layingRatePct(10, 0)));
    }

    @Test
    public void harvestYield() {
        assertEquals(4.0, ModuleCalc.yieldTPerHa(2000, 5000), 1e-9);
    }

    @Test
    public void pondAndWaterChecks() {
        assertEquals(1200, ModuleCalc.pondVolumeM3(20, 40, 1.5), 1e-9);
        assertEquals(420, ModuleCalc.biomassKg(1200, 350), 1e-9);
        assertTrue(ModuleCalc.waterFlags(28.0, 7.4, 6.8, 0.02).isEmpty());
        List<String> bad = ModuleCalc.waterFlags(28.0, 9.6, 2.5, 2.0);
        assertEquals(3, bad.size());
    }

    @Test
    public void basalArea() {
        // 40 cm DBH -> radius 0.2 m -> 0.1257 m².
        assertEquals(0.125664, ModuleCalc.basalAreaM2(40), 1e-6);
    }

    @Test
    public void serviceDue() {
        assertEquals(50, ModuleCalc.hoursToService(1200, 1000, 250), 1e-9);
        assertEquals(-10, ModuleCalc.hoursToService(1260, 1000, 250), 1e-9);
    }

    @Test
    public void dronePlan() {
        ModuleCalc.Mission m = ModuleCalc.mission(100_000, 5, 5, 20, 20, 15);
        assertEquals(20_000, m.pathM, 1e-9);
        assertEquals(20_000 / 5.0 / 60, m.flightMin, 1e-9);
        assertEquals(9, m.coverageHaPerH, 1e-9);
        assertEquals(200, m.sprayL, 1e-9);
        assertEquals(10, m.tankLoads);
        assertEquals(5, m.batteries);
        ModuleCalc.Mission survey = ModuleCalc.mission(100_000, 5, 5, 0, 0, 0);
        assertEquals(0, survey.tankLoads);
        assertEquals(0, survey.batteries);
    }
}
