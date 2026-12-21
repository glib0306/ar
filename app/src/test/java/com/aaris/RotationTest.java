package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.aaris.agro.Rotation;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RotationTest {
    @Test
    public void emptyFieldIsFree() {
        List<String> a = Rotation.advice(Collections.emptyList());
        assertEquals(1, a.size());
        assertTrue(a.get(0).startsWith("No crops"));
    }

    @Test
    public void cerealIsFollowedByLegume() {
        List<String> a = Rotation.advice(Arrays.asList("Fabaceae", "Poaceae"));
        assertTrue(a.get(0).contains("legume"));
        assertEquals(Collections.singleton("Poaceae"), Rotation.avoid(Arrays.asList("Fabaceae", "Poaceae")));
    }

    @Test
    public void repeatedFamilyIsWarned() {
        List<String> a = Rotation.advice(Arrays.asList("Solanaceae", "Solanaceae"));
        assertTrue(a.get(0).startsWith("Warning"));
        assertTrue(a.get(a.size() - 1).contains("Solanaceae"));
    }

    @Test
    public void longBreakFamiliesStayOnTheAvoidList() {
        // Cereal last season blocks for one season; beans the season before no longer block; tomato blocks for three.
        List<String> h = Arrays.asList("Brassicaceae", "Solanaceae", "Fabaceae", "Poaceae");
        assertEquals(Arrays.asList("Poaceae", "Solanaceae"), new java.util.ArrayList<>(Rotation.avoid(h)));
        // A cereal two seasons ago no longer blocks.
        assertEquals(Arrays.asList("Fabaceae", "Cucurbitaceae"),
                new java.util.ArrayList<>(Rotation.avoid(Arrays.asList("Poaceae", "Cucurbitaceae", "Fabaceae"))));
    }
}
