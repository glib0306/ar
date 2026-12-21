package com.aaris;

import static org.junit.Assert.assertEquals;

import com.aaris.agro.FarmCalc;

import org.junit.Test;

import java.util.List;

/** Hand-checked values for the module calculators. */
public class FarmCalcTest {
    @Test
    public void pumpSizing() {
        assertEquals(5.0, FarmCalc.flowM3h(10_000, 5, 10), 1e-9);
        // 10 L/s through 100 m of 100 mm pipe, C 140: about 1.66 m (Hazen-Williams tables).
        assertEquals(1.66, FarmCalc.frictionHeadM(36, 100, 100, 140), 0.03);
        assertEquals(1.273, FarmCalc.velocityMs(36, 100), 0.001);
        assertEquals(4.905, FarmCalc.pumpPowerKw(36, 30, 60), 0.001);
    }

    @Test
    public void irrigationTiming() {
        assertEquals(37.5, FarmCalc.readilyAvailableWaterMm(150, 0.5, 0.5), 1e-9);
        // 20 mm net at 80 % efficiency over 1000 m² is 25 m³; at 5 m³/h that takes 5 h.
        assertEquals(5.0, FarmCalc.runTimeHours(20, 1000, 80, 5), 1e-9);
        assertEquals(2.0, FarmCalc.tankVolumeM3(400, 5), 1e-9);
        assertEquals(1.596, FarmCalc.roundTankDiameterM(2, 1), 0.001);
        assertEquals(800, FarmCalc.rainHarvestLitres(100, 10, 0.8), 1e-9);
    }

    @Test
    public void nutrientDose() {
        assertEquals(1000, FarmCalc.gramsForPpm(150, 1000, 15), 1e-9);
        assertEquals(150, FarmCalc.ppmFromGrams(1000, 1000, 15), 1e-9);
    }

    @Test
    public void lightAndClimate() {
        assertEquals(11.52, FarmCalc.dli(200, 16), 1e-9);
        assertEquals(16, FarmCalc.hoursForDli(11.52, 200), 1e-9);
        assertEquals(1.267, FarmCalc.vpdKpa(25, 60), 0.005);
        assertEquals(16.7, FarmCalc.dewPointC(25, 60), 0.1);
        assertEquals(6800, FarmCalc.heatLossW(6.8, 100, 15, 5), 1e-9);
        assertEquals(0, FarmCalc.heatLossW(6.8, 100, 15, 20), 1e-9);
        assertEquals(14_400, FarmCalc.ventilationM3h(100, 0.04), 1e-9);
    }

    @Test
    public void degreeDaysUseBaseAndCap() {
        assertEquals(12.5, FarmCalc.gddPerDay(30, 15, 10, 30), 1e-9);
        assertEquals(10, FarmCalc.gddPerDay(35, 5, 10, 30), 1e-9);
        assertEquals(0, FarmCalc.gddPerDay(8, 2, 10, 30), 1e-9);
    }

    @Test
    public void cropsAndAnimals() {
        assertEquals(90, FarmCalc.fruitYieldKg(30, 20, 200, 25), 1e-9);
        assertEquals(2.0, FarmCalc.breakEvenYieldT(1000, 0.5), 1e-9);
        assertEquals(3000, FarmCalc.profit(2, 4, 0.5, 500), 1e-9);
        assertEquals(10, FarmCalc.dryMatterKg(400, 2.5), 1e-9);
        assertEquals(40, FarmCalc.asFedKg(10, 25), 1e-9);
    }

    @Test
    public void treeBiomassAndCarbon() {
        double agb = FarmCalc.treeBiomassKg(0.6, 30, 20);
        assertEquals(581, agb, 3);
        double c = FarmCalc.treeCarbonKg(100, 0.24);
        assertEquals(58.28, c, 1e-9);
        assertEquals(213.69, FarmCalc.co2FromCarbon(c), 0.01);
        assertEquals(0.7069, FarmCalc.stemVolumeM3(30, 20, 0.5), 0.0001);
    }

    @Test
    public void wetCoolWeatherRaisesBlightRisk() {
        List<String[]> r = FarmCalc.diseaseRisk(18, 95, 12);
        assertEquals("HIGH", r.get(0)[1]);
        assertEquals("HIGH", r.get(1)[1]);
        assertEquals("LOW", r.get(2)[1]);
        assertEquals("HIGH", r.get(3)[1]);
        List<String[]> dry = FarmCalc.diseaseRisk(24, 60, 0);
        assertEquals("LOW", dry.get(0)[1]);
        assertEquals("HIGH", dry.get(2)[1]);
    }
}
