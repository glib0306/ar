package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.service.QuizBuilder;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public class QuizBuilderTest {

    private static List<CropSpecies> crops(int n) {
        List<CropSpecies> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            CropSpecies c = new CropSpecies();
            c.commonName = "Crop" + i;
            c.scientificName = "Genus species" + i;
            c.family = "Family" + i;
            c.daysToMaturity = 60 + i * 10;
            c.soilPhMin = 5.0 + i * 0.1;
            c.soilPhMax = 7.0;
            out.add(c);
        }
        return out;
    }

    @Test
    public void questionsHaveFourDistinctOptionsAndTheRightAnswer() {
        List<CropSpecies> crops = crops(6);
        List<QuizBuilder.Question> qs = QuizBuilder.build(crops, Collections.<Disease>emptyList(), QuizBuilder.CROPS, 10, new Random(7));
        assertEquals(10, qs.size());
        for (QuizBuilder.Question q : qs) {
            assertEquals(4, q.options.size());
            assertEquals(4, new HashSet<>(q.options).size());
            assertTrue(q.correct >= 0 && q.correct < 4);
            assertTrue(q.source.startsWith("Source: crop_species"));
        }
    }

    @Test
    public void questionAnswersMatchTheRecords() {
        List<CropSpecies> crops = crops(5);
        for (QuizBuilder.Question q : QuizBuilder.build(crops, Collections.<Disease>emptyList(), QuizBuilder.CROPS, 15, new Random(1))) {
            String answer = q.options.get(q.correct);
            for (CropSpecies c : crops) {
                if (q.text.equals("Which plant family does " + c.commonName + " belong to?")) {
                    assertEquals(c.family, answer);
                }
                if (q.text.equals("What is the scientific name of " + c.commonName + "?")) {
                    assertEquals(c.scientificName, answer);
                }
            }
        }
    }

    @Test
    public void tooFewRecordsGiveNoQuestions() {
        List<QuizBuilder.Question> qs = QuizBuilder.build(crops(3), Collections.<Disease>emptyList(), QuizBuilder.CROPS, 10, new Random(1));
        assertTrue(qs.isEmpty());
    }

    @Test
    public void weedTopicUsesOnlyWeeds() {
        List<Disease> list = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Disease w = new Disease();
            w.name = "Weed" + i;
            w.category = "WEED";
            w.causalAgent = "Weedus " + i;
            w.symptoms = "Looks like weed " + i;
            list.add(w);
            Disease d = new Disease();
            d.name = "Blight" + i;
            d.category = "DISEASE";
            d.causalAgent = "Fungus " + i;
            list.add(d);
        }
        for (QuizBuilder.Question q : QuizBuilder.build(crops(0), list, QuizBuilder.WEEDS, 8, new Random(3))) {
            for (String o : q.options) {
                assertTrue(o, o.startsWith("Weed"));
            }
        }
    }

    @Test
    public void descriptionDoesNotNameItsAnswer() {
        assertEquals("the crop wilts before ___ emerges",
                QuizBuilder.mask("the crop wilts before Striga emerges", "Striga (witchweed)"));
        assertEquals("___ heads in clusters", QuizBuilder.mask("Parthenium heads in clusters", "Parthenium weed"));
        // General words such as "blight" stay, they do not identify one record.
        assertEquals("dark blight lesions", QuizBuilder.mask("dark blight lesions", "Late blight"));
    }
}
