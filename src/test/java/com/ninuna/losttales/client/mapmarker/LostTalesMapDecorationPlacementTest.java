package com.ninuna.losttales.client.mapmarker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class LostTalesMapDecorationPlacementTest {
    private static final int PROBE = 2;
    private static final int CHANNEL = 4096;
    private static final float CELL = 8.0F;
    private static final float JITTER = 0.42F;

    private static final LostTalesMapDecorationPlacement.GroundSampler
            EVERYWHERE =
            new LostTalesMapDecorationPlacement.GroundSampler() {
                @Override
                public boolean matches(int mapX, int mapY) {
                    return true;
                }
            };

    private static final LostTalesMapDecorationPlacement.GroundSampler
            NOWHERE =
            new LostTalesMapDecorationPlacement.GroundSampler() {
                @Override
                public boolean matches(int mapX, int mapY) {
                    return false;
                }
            };

    private static LostTalesMapDecorationPlacement.GroundSampler singleTile(
            final int atX, final int atY) {
        return new LostTalesMapDecorationPlacement.GroundSampler() {
            @Override
            public boolean matches(int mapX, int mapY) {
                return mapX == atX && mapY == atY;
            }
        };
    }

    private static LostTalesMapDecorationPlacement.GroundSampler patch(
            final int centreX, final int centreY, final double radius) {
        return new LostTalesMapDecorationPlacement.GroundSampler() {
            @Override
            public boolean matches(int mapX, int mapY) {
                int deltaX = mapX - centreX;
                int deltaY = mapY - centreY;
                return deltaX * deltaX + deltaY * deltaY <= radius * radius;
            }
        };
    }

    private static LostTalesMapDecorationPlacement.GroundSampler channel(
            final int atX, final int halfWidth) {
        return new LostTalesMapDecorationPlacement.GroundSampler() {
            @Override
            public boolean matches(int mapX, int mapY) {
                return Math.abs(mapX - atX) <= halfWidth;
            }
        };
    }

    @Test
    public void broadGroundCarriesDecoration() {
        assertTrue(LostTalesMapDecorationPlacement.isBroadSite(
                EVERYWHERE, 400, 300, PROBE));
    }

    @Test
    public void groundOfTheWrongKindNeverDoes() {
        assertFalse(LostTalesMapDecorationPlacement.isBroadSite(
                NOWHERE, 400, 300, PROBE));
        assertFalse("a sampler that is not there must not crash the map",
                LostTalesMapDecorationPlacement.isBroadSite(
                        null, 0, 0, PROBE));
        assertFalse("a probe of no size must not pass everything",
                LostTalesMapDecorationPlacement.isBroadSite(
                        EVERYWHERE, 0, 0, 0));
    }

    @Test
    public void pondsSingleTilesAndRiversAreRejected() {
        assertFalse("a single pixel grew a decoration",
                LostTalesMapDecorationPlacement.isBroadSite(
                        singleTile(400, 300), 400, 300, PROBE));
        assertFalse("a patch smaller than the probe ring qualified",
                LostTalesMapDecorationPlacement.isBroadSite(
                        patch(400, 300, 1.5D), 400, 300, PROBE));
        assertFalse("a river qualified",
                LostTalesMapDecorationPlacement.isBroadSite(
                        channel(400, 1), 400, 300, PROBE));
    }

    @Test
    public void groundLargerThanTheProbeQualifies() {
        assertTrue(LostTalesMapDecorationPlacement.isBroadSite(
                patch(400, 300, PROBE * 2 + 2.0D), 400, 300, PROBE));
    }

    @Test
    public void aWideRiverIsStillARiver() {
        for (int halfWidth = 0; halfWidth <= 2; halfWidth++) {
            assertFalse("a channel " + (halfWidth * 2 + 1)
                            + " pixels across grew waves",
                    LostTalesMapDecorationPlacement.isBroadSite(
                            channel(400, halfWidth), 400, 300, PROBE));
        }
    }

    @Test
    public void aNarrowerProbeAcceptsNarrowerWater() {
        assertTrue("a narrow probe could not reach a river",
                LostTalesMapDecorationPlacement.isBroadSite(
                        channel(400, 1), 400, 300, 1));
        assertFalse("a single-pixel stream is still too thin for a hull",
                LostTalesMapDecorationPlacement.isBroadSite(
                        channel(400, 0), 400, 300, 1));
    }

    @Test
    public void shipsWantACoastRatherThanOpenSea() {
        assertFalse("a ship was moored in the middle of the sea",
                LostTalesMapDecorationPlacement.isShoreSite(
                        EVERYWHERE, 400, 300, 3));
        assertFalse("a ship was moored on dry land",
                LostTalesMapDecorationPlacement.isShoreSite(
                        NOWHERE, 400, 300, 3));
        assertTrue("a ship could not find a coast",
                LostTalesMapDecorationPlacement.isShoreSite(
                        coast(400), 399, 300, 3));
        assertTrue("a ship could not find a river",
                LostTalesMapDecorationPlacement.isShoreSite(
                        channel(400, 1), 400, 300, 3));
        assertFalse(LostTalesMapDecorationPlacement.isShoreSite(
                coast(400), 405, 300, 3));
    }

    @Test
    public void wavesFormATaperedBandOutsideTheCoast() {
        LostTalesMapDecorationPlacement.GroundSampler water = coast(400);
        float near = LostTalesMapDecorationPlacement.coastalWaterWeight(
                water, 398, 300, 84);
        float middle = LostTalesMapDecorationPlacement.coastalWaterWeight(
                water, 350, 300, 84);
        float far = LostTalesMapDecorationPlacement.coastalWaterWeight(
                water, 320, 300, 84);
        float openSea = LostTalesMapDecorationPlacement.coastalWaterWeight(
                water, 290, 300, 84);

        assertTrue("waves did not gather outside the shoreline", near > 0.0F);
        assertTrue("wave density did not taper towards its outer edge",
                near > middle);
        assertTrue("the extended outer wave band ended too abruptly",
                middle > far && far > 0.0F);
        assertEquals("open ocean still filled with waves",
                0.0F, openSea, 0.0F);
        assertEquals("a wave was placed on land", 0.0F,
                LostTalesMapDecorationPlacement.coastalWaterWeight(
                        water, 405, 300, 28), 0.0F);
    }

    private static LostTalesMapDecorationPlacement.GroundSampler coast(
            final int atX) {
        return new LostTalesMapDecorationPlacement.GroundSampler() {
            @Override
            public boolean matches(int mapX, int mapY) {
                return mapX < atX;
            }
        };
    }

    @Test
    public void placementIsFixedAndVaried() {
        for (int cellX = -20; cellX <= 20; cellX++) {
            for (int cellY = -20; cellY <= 20; cellY++) {
                assertEquals(
                        LostTalesMapDecorationPlacement.siteX(
                                cellX, cellY, CHANNEL, CELL, JITTER),
                        LostTalesMapDecorationPlacement.siteX(
                                cellX, cellY, CHANNEL, CELL, JITTER),
                        0.0F);
                assertEquals(
                        LostTalesMapDecorationPlacement.hasSite(
                                cellX, cellY, CHANNEL, 0.5F),
                        LostTalesMapDecorationPlacement.hasSite(
                                cellX, cellY, CHANNEL, 0.5F));
            }
        }

        int occupied = 0;
        for (int cellX = 0; cellX < 40; cellX++) {
            for (int cellY = 0; cellY < 40; cellY++) {
                if (LostTalesMapDecorationPlacement.hasSite(
                        cellX, cellY, CHANNEL, 0.55F)) {
                    occupied++;
                }
            }
        }
        assertTrue("the lattice was empty", occupied > 500);
        assertTrue("the lattice was full, so decorations would tile",
                occupied < 1300);
    }

    // Two kinds in one cell need different layouts, or every tree would stand where a wave would
    // be.
    @Test
    public void differentKindsGetDifferentLayouts() {
        int agreements = 0;
        for (int cellX = 0; cellX < 30; cellX++) {
            for (int cellY = 0; cellY < 30; cellY++) {
                float first = LostTalesMapDecorationPlacement.siteX(
                        cellX, cellY, CHANNEL, CELL, JITTER);
                float second = LostTalesMapDecorationPlacement.siteX(
                        cellX, cellY, CHANNEL + 64, CELL, JITTER);
                if (Math.abs(first - second) < 0.001F) {
                    agreements++;
                }
            }
        }
        assertTrue("two kinds were laid out identically", agreements < 20);
    }

    @Test
    public void aSiteStaysInsideItsCell() {
        for (int cellX = -5; cellX <= 5; cellX++) {
            for (int cellY = -5; cellY <= 5; cellY++) {
                float x = LostTalesMapDecorationPlacement.siteX(
                        cellX, cellY, CHANNEL, CELL, JITTER);
                float y = LostTalesMapDecorationPlacement.siteY(
                        cellX, cellY, CHANNEL, CELL, JITTER);
                assertTrue("a decoration left its cell",
                        x >= cellX * CELL && x <= (cellX + 1) * CELL);
                assertTrue("a decoration left its cell",
                        y >= cellY * CELL && y <= (cellY + 1) * CELL);
            }
        }
    }

    @Test
    public void clusteringGivesCrowdedAndEmptyCountryAlike() {
        int crowded = 0;
        int bare = 0;
        int occupied = 0;
        int cells = 0;
        for (int cellX = 0; cellX < 90; cellX++) {
            for (int cellY = 0; cellY < 90; cellY++) {
                float weight = LostTalesMapDecorationPlacement.clusterWeight(
                        cellX * CELL, cellY * CELL, CHANNEL, 90.0F);
                assertTrue("the field left its range", weight >= 0.0F);
                if (weight > 1.3F) {
                    crowded++;
                }
                if (weight < 0.25F) {
                    bare++;
                }
                cells++;
                if (LostTalesMapDecorationPlacement.hasClusteredSite(
                        cellX, cellY, CHANNEL, 0.5F, CELL, 90.0F)) {
                    occupied++;
                }
            }
        }
        assertTrue("the map has no crowded country at all", crowded > 200);
        assertTrue("the map has no empty country at all", bare > 200);
        assertTrue("clustering emptied the map", occupied > cells / 6);
        assertTrue("clustering filled the map", occupied < cells * 3 / 4);

        assertEquals(
                LostTalesMapDecorationPlacement.clusterWeight(
                        512.0F, -64.0F, CHANNEL, 90.0F),
                LostTalesMapDecorationPlacement.clusterWeight(
                        512.0F, -64.0F, CHANNEL, 90.0F), 0.0F);
    }

    @Test
    public void clustersAreBroadRatherThanPerCell() {
        float steepest = 0.0F;
        for (int cellX = 0; cellX < 60; cellX++) {
            for (int cellY = 0; cellY < 60; cellY++) {
                float here = LostTalesMapDecorationPlacement.clusterWeight(
                        cellX * 10.0F, cellY * 10.0F, CHANNEL, 200.0F);
                float next = LostTalesMapDecorationPlacement.clusterWeight(
                        (cellX + 1) * 10.0F, cellY * 10.0F, CHANNEL, 200.0F);
                steepest = Math.max(steepest, Math.abs(next - here));
            }
        }
        assertTrue("the field changes too fast to read as country: "
                + steepest, steepest < 0.5F);
    }

    @Test
    public void treesAreStillAndVariedInsteadOfAnimated() {
        LostTalesMapDecorationSprite tree =
                LostTalesMapDecorationSprite.TREE;
        assertFalse("trees must not animate", tree.isAnimated());
        assertTrue("a wood drawn from one picture repeats visibly",
                tree.getVariants() >= 2);
        for (long tick = 0L; tick < 500L; tick += 7L) {
            assertEquals("a tree moved", 0, tree.frameAt(tick, 3));
        }
        assertTrue("mountains must not animate either",
                !LostTalesMapDecorationSprite.MOUNTAIN.isAnimated());

        int mirrored = 0;
        float smallest = Float.MAX_VALUE;
        float largest = 0.0F;
        for (int cellX = 0; cellX < 40; cellX++) {
            for (int cellY = 0; cellY < 40; cellY++) {
                if (LostTalesMapDecorationPlacement.siteMirror(
                        cellX, cellY, CHANNEL)) {
                    mirrored++;
                }
                float scale = LostTalesMapDecorationPlacement.siteScale(
                        cellX, cellY, CHANNEL, 0.16F);
                smallest = Math.min(smallest, scale);
                largest = Math.max(largest, scale);
            }
        }
        assertTrue("every site faced the same way",
                mirrored > 400 && mirrored < 1200);
        assertTrue("sites must differ in size",
                largest - smallest > 0.2F);
        assertTrue("no site may be turned inside out or doubled",
                smallest > 0.8F && largest < 1.2F);
    }

    @Test
    public void animationLoopsSteadilyAndOutOfPhase() {
        LostTalesMapDecorationSprite sprite =
                LostTalesMapDecorationSprite.WAVE;
        boolean advanced = false;
        int previous = sprite.frameAt(0L, 0);
        double frameWidth = sprite.frameUMax(0) - sprite.frameUMin(0);
        for (long tick = 0L; tick < 400L; tick++) {
            int frame = sprite.frameAt(tick, 0);
            assertTrue("the animation left its sheet", frame >= 0
                    && Math.abs(sprite.frameUMin(frame) - frame * frameWidth)
                            < 0.0001D);
            advanced |= frame != previous;
            previous = frame;
        }
        assertTrue("the animation never advanced", advanced);
        assertTrue(sprite.frameAt(-500L, 7) >= 0);

        boolean differs = false;
        for (int phase = 0; phase < 20; phase++) {
            differs |= sprite.frameAt(100L, phase)
                    != sprite.frameAt(100L, 0);
        }
        assertTrue("every wave beats in unison", differs);
    }

    @Test
    public void zoomingNeverSwapsOneScatterForAnother() {
        for (LostTalesMapDecorationSprite kind
                : LostTalesMapDecorationSprite.values()) {
            assertTrue(kind + " is missing at the closest zoom",
                    visibilityAt(kind, (float)Math.pow(2.0D,
                            LostTalesLotrMapGui.SMOOTH_ZOOM_MAX)) > 0.0F);
            // Zoom isn't an input to placement, so a kind that goes when zooming out stays gone.
            boolean gone = false;
            for (float zoomExp = LostTalesLotrMapGui.SMOOTH_ZOOM_MAX;
                 zoomExp >= LostTalesLotrMapGui.SMOOTH_ZOOM_MIN;
                 zoomExp -= 0.05F) {
                boolean drawn = visibilityAt(kind,
                        (float)Math.pow(2.0D, zoomExp)) > 0.0F;
                assertFalse(kind + " came back at " + zoomExp,
                        drawn && gone);
                gone = !drawn;
            }
        }
    }

    private static float visibilityAt(LostTalesMapDecorationSprite kind,
                                      float zoomScale) {
        return kind.visibilityAlpha(kind.getWorldWidth() * zoomScale);
    }

    @Test
    public void everyKindIsSizedInMapPixels() {
        LostTalesMapDecorationSprite[] sprites =
                LostTalesMapDecorationSprite.values();
        for (int index = 0; index < sprites.length; index++) {
            LostTalesMapDecorationSprite sprite = sprites[index];
            assertTrue(sprite.name() + " has no width",
                    sprite.getWorldWidth() > 0.0F);
            assertTrue(sprite.name() + " has no height",
                    sprite.getWorldHeight() > 0.0F);
            assertEquals(sprite.name() + " must cover its whole sheet",
                    1.0D, sprite.frameUMax(Integer.MAX_VALUE), 0.0001D);
            assertEquals(sprite.name() + " must start at its sheet's edge",
                    0.0D, sprite.frameUMin(0), 0.0001D);
        }
    }

    @Test
    public void decorationsArePaintedFromTheBackForwards() {
        int far = LostTalesMapDecorationRenderer.depthOf(20.0F);
        int middle = LostTalesMapDecorationRenderer.depthOf(140.0F);
        int near = LostTalesMapDecorationRenderer.depthOf(300.0F);
        assertTrue("the order must run down the screen",
                far < middle && middle < near);

        assertTrue("the order is too coarse to separate close neighbours",
                LostTalesMapDecorationRenderer.depthOf(140.0F)
                        < LostTalesMapDecorationRenderer.depthOf(140.3F));

        assertTrue(LostTalesMapDecorationRenderer.depthOf(-900000.0F)
                <= LostTalesMapDecorationRenderer.depthOf(0.0F));
        assertTrue(LostTalesMapDecorationRenderer.depthOf(900000.0F)
                >= LostTalesMapDecorationRenderer.depthOf(0.0F));
        assertTrue("the order must never go negative",
                LostTalesMapDecorationRenderer.depthOf(-900000.0F) >= 0);
    }

    @Test
    public void physicalSpritesAreOpaqueButSurfaceDetailsStaySoft() {
        assertEquals(1.0F,
                LostTalesMapDecorationRenderer.maximumAlpha(
                        LostTalesMapDecorationSprite.MOUNTAIN), 0.0F);
        assertEquals(1.0F,
                LostTalesMapDecorationRenderer.maximumAlpha(
                        LostTalesMapDecorationSprite.TREE), 0.0F);
        assertTrue(LostTalesMapDecorationRenderer.maximumAlpha(
                LostTalesMapDecorationSprite.WAVE) < 1.0F);
        assertEquals(1.0F,
                LostTalesMapDecorationRenderer.maximumAlpha(
                        LostTalesMapDecorationSprite.SHIP), 0.0F);
    }

    @Test
    public void decorationsAreCulledWhenTinyAndFadeInAsTheyGrow() {
        for (LostTalesMapDecorationSprite kind
                : LostTalesMapDecorationSprite.values()) {
            assertTrue(kind + " is missing at a readable size",
                    visibilityAt(kind, 1.0F) > 0.0F);
            assertTrue(kind + " is missing zoomed in",
                    visibilityAt(kind, 24.0F) > 0.0F);
            assertEquals("a sub-pixel decoration must be culled",
                    0.0F, visibilityAt(kind, 0.02F), 0.0F);

            boolean foundPartial = false;
            for (float scale = 0.02F; scale <= 1.0F; scale += 0.01F) {
                float alpha = visibilityAt(kind, scale);
                foundPartial |= alpha > 0.0F && alpha < 1.0F;
            }
            assertTrue(kind + " has a hard visibility step",
                    foundPartial);
        }
    }

    @Test
    public void largeLandmarksOutliveSmallSurfaceDetail() {
        float scale = 0.3F;
        assertTrue(visibilityAt(LostTalesMapDecorationSprite.MOUNTAIN, scale)
                > visibilityAt(LostTalesMapDecorationSprite.WAVE, scale));
    }

    @Test
    public void howMuchOfEachKindIsStandingUp() {
        assertEquals("a mountain is all height", 1.0F,
                LostTalesMapDecorationSprite.MOUNTAIN.getStanding(), 0.0F);
        assertEquals("a wave is not standing on anything", 0.0F,
                LostTalesMapDecorationSprite.WAVE.getStanding(), 0.0F);
        assertTrue("a tree stands, but not like a mountain",
                LostTalesMapDecorationSprite.TREE.getStanding() > 0.0F
                        && LostTalesMapDecorationSprite.TREE.getStanding()
                                < LostTalesMapDecorationSprite.MOUNTAIN
                                        .getStanding());

        LostTalesMapDecorationSprite[] sprites =
                LostTalesMapDecorationSprite.values();
        for (int index = 0; index < sprites.length; index++) {
            float standing = sprites[index].getStanding();
            assertTrue(sprites[index].name() + " left its range",
                    standing >= 0.0F && standing <= 1.0F);
        }
    }

    @Test
    public void transparentRowsBelowArtworkDoNotLiftItsVisibleFoot() {
        assertEquals("mountain ink must end exactly at its ground anchor",
                1.0F,
                LostTalesMapDecorationSprite.MOUNTAIN.footOffset(16.0F),
                0.0F);
        assertEquals("ship ink has two transparent rows below its hull",
                2.0F,
                LostTalesMapDecorationSprite.SHIP.footOffset(16.0F),
                0.0F);
    }

    @Test
    public void shadowKeepsItsBaseAndShearsTheActualSpriteToTheRight() {
        float[] quad = new float[8];
        LostTalesMapDecorationRenderer.positionShadowQuad(
                10.0F, 60.0F, 30.0F, 20.0F, 1.0F, quad);

        assertEquals(10.0F, quad[0], 0.0F);
        assertEquals(60.0F, quad[1], 0.0F);
        assertEquals(30.0F, quad[2], 0.0F);
        assertEquals(60.0F, quad[3], 0.0F);
        assertTrue("the projected top did not reach right", quad[4] > 30.0F);
        assertTrue("the projected top dropped below its source", quad[5] > 20.0F);
        assertEquals("projection changed the sprite silhouette's width",
                20.0F, quad[4] - quad[6], 0.001F);
    }

    @Test
    public void shadowStartsBehindItsSpriteAndMovesWithoutASnap() {
        float[] flat = new float[8];
        float[] barelyTilted = new float[8];
        LostTalesMapDecorationRenderer.positionShadowQuad(
                10.0F, 60.0F, 30.0F, 20.0F, 0.0F, flat);
        LostTalesMapDecorationRenderer.positionShadowQuad(
                10.0F, 60.0F, 30.0F, 20.0F, 0.001F, barelyTilted);

        assertArrayEquals(new float[] {
                10.0F, 60.0F, 30.0F, 60.0F,
                30.0F, 20.0F, 10.0F, 20.0F
        }, flat, 0.0F);
        assertTrue(barelyTilted[4] > flat[4]);
        assertTrue(barelyTilted[4] - flat[4] < 0.1F);
        assertTrue(barelyTilted[5] > flat[5]);
        assertTrue(barelyTilted[5] - flat[5] < 0.1F);
    }
}
