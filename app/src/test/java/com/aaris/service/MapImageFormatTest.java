package com.aaris.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.IOException;

public class MapImageFormatTest {
    @Test
    public void recognisesRasterTilesAndRefusesVectorTiles() throws IOException {
        assertEquals("png", MapService.imageFormat(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0}));
        assertEquals("jpg", MapService.imageFormat(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertEquals("webp", MapService.imageFormat("RIFF\0\0\0\0WEBPVP8 ".getBytes("US-ASCII")));
        try {
            MapService.imageFormat(new byte[]{0x1F, (byte) 0x8B, 8, 0});
            fail();
        } catch (IOException expected) {
            // gzip-compressed vector tile
        }
    }

    @Test
    public void quotesTableNames() {
        assertEquals("\"my \"\"odd\"\" table\"", MapService.quote("my \"odd\" table"));
    }
}
