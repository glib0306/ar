package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.service.KnowledgePackage;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class KnowledgePackageTest {
    @Test
    public void roundTripKeepsFieldsAndCropLinks() {
        CropSpecies c = new CropSpecies();
        c.id = 7;
        c.commonName = "Okra";
        c.family = "Malvaceae";
        c.daysToMaturity = 60;
        c.soilPhMin = 6.0;
        Disease d = new Disease();
        d.name = "Okra yellow vein mosaic";
        d.category = "DISEASE";
        d.cropSpeciesId = 7L;
        d.symptoms = "Yellow veins";
        Map<Long, String> names = new HashMap<>();
        names.put(7L, "Okra");
        String json = KnowledgePackage.write("Test", Collections.singletonList(c), Collections.singletonList(d), names);

        KnowledgePackage p = KnowledgePackage.parse(json);
        assertEquals("Test", p.title);
        assertEquals("Okra", p.crops.get(0).commonName);
        assertEquals(Integer.valueOf(60), p.crops.get(0).daysToMaturity);
        assertEquals(6.0, p.crops.get(0).soilPhMin, 1e-9);
        assertNull(p.crops.get(0).soilPhMax);
        assertEquals("Okra yellow vein mosaic", p.diseases.get(0).name);
        assertEquals("Okra", p.diseaseCrops.get(0));
        assertEquals("Yellow veins", p.diseases.get(0).symptoms);
    }

    @Test
    public void rejectsOtherFilesWithAReadableMessage() {
        expectFailure("{\"hello\": 1}", "not an AARIS");
        expectFailure("not json", "not valid JSON");
        expectFailure("{\"format\":\"aaris-knowledge\",\"version\":1}", "empty");
        expectFailure("{\"format\":\"aaris-knowledge\",\"version\":1,\"diseases\":[{\"name\":\"X\",\"category\":\"VIRUS\"}]}", "category");
        expectFailure("{\"format\":\"aaris-knowledge\",\"version\":2,\"crops\":[{\"commonName\":\"A\"}]}", "newer");
    }

    @Test
    public void categoryIsCaseInsensitive() {
        KnowledgePackage p = KnowledgePackage.parse(
                "{\"format\":\"aaris-knowledge\",\"version\":1,\"diseases\":[{\"name\":\"Couch grass\",\"category\":\"weed\"}]}");
        assertEquals("WEED", p.diseases.get(0).category);
    }

    private static void expectFailure(String json, String fragment) {
        try {
            KnowledgePackage.parse(json);
            fail("Expected failure for " + json);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(fragment));
        }
    }
}
