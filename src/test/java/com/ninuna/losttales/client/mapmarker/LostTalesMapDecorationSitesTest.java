package com.ninuna.losttales.client.mapmarker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public final class LostTalesMapDecorationSitesTest {
    private static final int IMAGE_WIDTH = 3200;
    private static final int IMAGE_HEIGHT = 4000;
    private static final float CELL = 40.0F;

    private static final class EveryFourth
            implements LostTalesMapDecorationSites.SiteRule {
        private int groundAsked;

        @Override
        public boolean hasSite(int cellX, int cellY) {
            return ((cellX + cellY) & 3) == 0;
        }

        @Override
        public void position(int cellX, int cellY, float[] result) {
            result[0] = (cellX + 0.5F) * CELL;
            result[1] = (cellY + 0.5F) * CELL;
        }

        @Override
        public boolean isGround(float mapX, float mapY) {
            this.groundAsked++;
            return mapX < IMAGE_WIDTH / 2;
        }
    }

    private static LostTalesMapDecorationSites built(
            LostTalesMapDecorationSites.SiteRule rule) {
        LostTalesMapDecorationSites sites =
                new LostTalesMapDecorationSites();
        for (int pass = 0; pass < 500 && !sites.isComplete(); pass++) {
            sites.advance(rule, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        }
        return sites;
    }

    @Test
    public void theMapIsResolvedASliceAtATime() {
        LostTalesMapDecorationSites sites =
                new LostTalesMapDecorationSites();
        EveryFourth rule = new EveryFourth();

        sites.advance(rule, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        assertFalse("the whole map was walked in one go", sites.isComplete());
        int afterOne = sites.getCount();

        for (int pass = 0; pass < 500 && !sites.isComplete(); pass++) {
            sites.advance(rule, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        }
        assertTrue("the walk never finished", sites.isComplete());
        assertTrue("later slices found nothing",
                sites.getCount() > afterOne);

        int found = sites.getCount();
        sites.advance(rule, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        assertEquals("a finished walk was run again", found, sites.getCount());
    }

    @Test
    public void everySiteTheRuleAllowsIsFoundExactlyOnce() {
        EveryFourth rule = new EveryFourth();
        LostTalesMapDecorationSites sites = built(rule);

        int expected = 0;
        int lastX = (int)Math.ceil(IMAGE_WIDTH / CELL);
        int lastY = (int)Math.ceil(IMAGE_HEIGHT / CELL);
        for (int cellX = 0; cellX <= lastX; cellX++) {
            for (int cellY = 0; cellY <= lastY; cellY++) {
                if (rule.hasSite(cellX, cellY)
                        && (cellX + 0.5F) * CELL < IMAGE_WIDTH / 2) {
                    expected++;
                }
            }
        }
        assertEquals("the walk missed sites", expected, sites.getCount());
        assertTrue("the map came out empty", sites.getCount() > 100);

        Set<Long> seen = new HashSet<Long>();
        for (int index = 0; index < sites.getCount(); index++) {
            assertTrue("a site was found twice", seen.add(Long.valueOf(
                    ((long)sites.getCellX(index) << 32)
                            ^ sites.getCellY(index))));
            assertEquals("a site moved away from its cell",
                    (sites.getCellX(index) + 0.5F) * CELL,
                    sites.getX(index), 0.0001F);
        }
    }

    @Test
    public void theGroundIsOnlyAskedAboutWhereThereIsSomethingToPlace() {
        EveryFourth rule = new EveryFourth();
        built(rule);

        int cells = ((int)Math.ceil(IMAGE_WIDTH / CELL) + 1)
                * ((int)Math.ceil(IMAGE_HEIGHT / CELL) + 1);
        assertTrue("the ground was sampled for cells with no site in them",
                rule.groundAsked < cells / 3);
        assertTrue("the ground was never sampled", rule.groundAsked > 0);
    }

    @Test
    public void leavingAWorldForgetsWhereItsTreesStood() {
        EveryFourth rule = new EveryFourth();
        LostTalesMapDecorationSites sites = built(rule);
        assertTrue(sites.getCount() > 0);

        sites.clear();
        assertEquals(0, sites.getCount());
        assertFalse(sites.isComplete());

        sites.advance(rule, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        int firstSlice = sites.getCount();
        sites.advance(rule, CELL, IMAGE_WIDTH / 2, IMAGE_HEIGHT / 2);
        assertTrue("a new map image must start the walk again",
                sites.getCount() <= firstSlice);
    }

    @Test
    public void anUnmeasuredMapImageIsSurvived() {
        LostTalesMapDecorationSites sites =
                new LostTalesMapDecorationSites();
        sites.advance(new EveryFourth(), CELL, 0, 0);
        sites.advance(null, CELL, IMAGE_WIDTH, IMAGE_HEIGHT);
        sites.advance(new EveryFourth(), 0.0F, IMAGE_WIDTH, IMAGE_HEIGHT);

        assertEquals(0, sites.getCount());
        assertFalse(sites.isComplete());
    }
}
