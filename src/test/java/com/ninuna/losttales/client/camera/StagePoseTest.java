package com.ninuna.losttales.client.camera;

import com.ninuna.losttales.client.motion.MotionTestSettings;
import com.ninuna.losttales.config.LostTalesConfig;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class StagePoseTest {

    private static final float EPSILON = 0.001F;
    private static final float THIRTY_PIXELS_OF_TURN =
            30.0F * StagePose.DEGREES_PER_DRAG_PIXEL;
    private static final float TWO_NOTCHES_NEARER = 1.12F * 1.12F;

    private long clock = 1L;

    private void settle(StagePose pose) {
        for (int frame = 0; frame < 60; frame++) {
            this.clock += 100000000L;
            pose.advance(this.clock);
        }
    }

    @Test
    public void startsSquareToTheScreen() {
        StagePose pose = new StagePose();
        settle(pose);
        assertEquals(0.0F, pose.getShownYaw(), EPSILON);
        assertEquals(0.0F, pose.getShownPitch(), EPSILON);
        assertEquals(1.0F, pose.getShownZoom(), EPSILON);
    }

    @Test
    public void draggingRightTurnsTheFrontToTheRight() {
        StagePose pose = new StagePose();
        pose.drag(10, 0);
        settle(pose);
        assertTrue(pose.getShownYaw() > 0.0F);
        pose.drag(-20, 0);
        settle(pose);
        assertTrue(pose.getShownYaw() < 0.0F);
    }

    @Test
    public void draggingDownLeansTheHeadTowardTheViewerWithinItsLimit() {
        StagePose pose = new StagePose();
        pose.drag(0, 10);
        settle(pose);
        assertTrue(pose.getShownPitch() > 0.0F);
        pose.drag(0, 10000);
        settle(pose);
        assertEquals(StagePose.PITCH_LIMIT, pose.getShownPitch(), EPSILON);
        pose.drag(0, -20000);
        settle(pose);
        assertEquals(-StagePose.PITCH_LIMIT, pose.getShownPitch(), EPSILON);
    }

    @Test
    public void theYawWrapsRatherThanGrowingWithoutEnd() {
        StagePose pose = new StagePose();
        pose.drag(100000, 0);
        settle(pose);
        assertTrue(pose.getShownYaw() >= -180.0F && pose.getShownYaw() < 180.0F);
        assertEquals(-180.0F, StagePose.wrap(180.0F), EPSILON);
        assertEquals(10.0F, StagePose.wrap(370.0F), EPSILON);
        assertEquals(-10.0F, StagePose.wrap(-370.0F), EPSILON);
    }

    @Test
    public void theWheelZoomsWithinItsLimitsAndForwardBringsNearer() {
        StagePose pose = new StagePose();
        pose.wheel(1);
        settle(pose);
        assertTrue(pose.getShownZoom() > 1.0F);
        pose.wheel(100);
        settle(pose);
        assertEquals(StagePose.ZOOM_MAX, pose.getShownZoom(), EPSILON);
        pose.wheel(-200);
        settle(pose);
        assertEquals(StagePose.ZOOM_MIN, pose.getShownZoom(), EPSILON);
        pose.wheel(0);
        settle(pose);
        assertEquals(StagePose.ZOOM_MIN, pose.getShownZoom(), EPSILON);
    }

    @Test
    public void resetStandsItSquareAgain() {
        StagePose pose = new StagePose();
        pose.drag(30, 30);
        pose.wheel(3);
        settle(pose);
        pose.reset();
        settle(pose);
        assertEquals(0.0F, pose.getShownYaw(), EPSILON);
        assertEquals(0.0F, pose.getShownPitch(), EPSILON);
        assertEquals(1.0F, pose.getShownZoom(), EPSILON);
    }

    @Test
    public void withMotionReducedTheCameraArrivesAtOnce() {
        MotionTestSettings settings = MotionTestSettings.reset();
        try {
            LostTalesConfig.reducedMotion = true;
            StagePose pose = new StagePose();
            long now = 1000000000L;
            pose.advance(now);
            pose.drag(30, 0);
            pose.wheel(2);
            pose.advance(now + 16000000L);
            assertEquals(THIRTY_PIXELS_OF_TURN, pose.getShownYaw(), EPSILON);
            assertEquals(TWO_NOTCHES_NEARER, pose.getShownZoom(), EPSILON);
        } finally {
            settings.restore();
        }
    }

    @Test
    public void whatIsShownEasesTowardWhatWasAskedAndArrives() {
        StagePose pose = new StagePose();
        long now = 1000000000L;
        pose.advance(now);
        pose.drag(30, 0);
        pose.wheel(2);
        pose.advance(now + 16000000L);
        assertTrue(pose.getShownYaw() > 0.0F);
        assertTrue(pose.getShownYaw() < THIRTY_PIXELS_OF_TURN);
        assertTrue(pose.getShownZoom() > 1.0F);
        assertTrue(pose.getShownZoom() < TWO_NOTCHES_NEARER);
        for (int frame = 1; frame <= 60; frame++) {
            pose.advance(now + 16000000L + frame * 16000000L);
        }
        assertEquals(THIRTY_PIXELS_OF_TURN, pose.getShownYaw(), 0.01F);
        assertEquals(TWO_NOTCHES_NEARER, pose.getShownZoom(), 0.001F);
    }

    @Test
    public void theFirstFrameAndAResetShowTheAskedPoseAtOnce() {
        StagePose pose = new StagePose();
        pose.drag(40, 10);
        pose.advance(5000000000L);
        assertEquals(40.0F * StagePose.DEGREES_PER_DRAG_PIXEL,
                pose.getShownYaw(), EPSILON);
        assertEquals(10.0F * 0.45F, pose.getShownPitch(), EPSILON);
        pose.reset();
        pose.advance(6000000000L);
        assertEquals(0.0F, pose.getShownYaw(), EPSILON);
        assertEquals(1.0F, pose.getShownZoom(), EPSILON);
    }

    @Test
    public void theEaseTakesTheShortWayRoundTheCircle() {
        StagePose pose = new StagePose();
        pose.drag(170.0F / StagePose.DEGREES_PER_DRAG_PIXEL, 0.0F);
        pose.advance(1000000000L);
        pose.drag(30.0F / StagePose.DEGREES_PER_DRAG_PIXEL, 0.0F);
        pose.advance(1016000000L);
        assertTrue(pose.getShownYaw() > 170.0F || pose.getShownYaw() < -160.0F);
    }

    @Test
    public void theHeadFollowsAPointerBesideItWhileFacingOut() {
        StagePose pose = new StagePose();
        assertEquals(0.0F, pose.headYawToward(0.0F), EPSILON);
        float right = pose.headYawToward(40.0F);
        float left = pose.headYawToward(-40.0F);
        assertTrue(right > 0.0F);
        assertEquals(-right, left, EPSILON);
        assertTrue(right <= StagePose.HEAD_FOLLOW_LIMIT);
        assertTrue(pose.headPitchToward(40.0F) > 0.0F);
        assertTrue(pose.headPitchToward(-40.0F) < 0.0F);
    }

    @Test
    public void theHeadLetsThePointerGoOnceTheFigureIsTurnedAway() {
        StagePose pose = new StagePose();
        pose.drag(180.0F / StagePose.DEGREES_PER_DRAG_PIXEL, 0.0F);
        pose.advance(1L);
        assertEquals(0.0F, pose.headYawToward(40.0F), EPSILON);
        assertEquals(0.0F, pose.headPitchToward(40.0F), EPSILON);
    }

    @Test
    public void thePageShotAndThePlayersTurnAddUp() {
        StagePose pose = new StagePose();
        pose.setShot(StageShot.FULL_BACK);
        pose.drag(30.0F / StagePose.DEGREES_PER_DRAG_PIXEL, 0.0F);
        pose.advance(1L);
        assertEquals(-150.0F, pose.getShownYaw(), EPSILON);
        assertEquals(StageShot.FULL_BACK.getFocus(), pose.getShownFocus(), EPSILON);
        pose.wheel(1);
        pose.advance(1L + 16000000L);
        assertTrue(pose.getShownZoom() > StageShot.FULL_BACK.getZoom());
        pose.reset();
        pose.advance(3L);
        assertEquals(180.0F, Math.abs(pose.getShownYaw()), EPSILON);
        assertEquals(StageShot.FULL_BACK.getZoom(), pose.getShownZoom(), EPSILON);
    }

    @Test
    public void thePanIsBoundedAndLetGoByReset() {
        StagePose pose = new StagePose();
        pose.pan(10.0F, -5.0F);
        settle(pose);
        assertEquals(10.0F, pose.getShownPanX(), EPSILON);
        assertEquals(-5.0F, pose.getShownPanY(), EPSILON);
        pose.pan(10000.0F, 10000.0F);
        settle(pose);
        assertEquals(StagePose.PAN_LIMIT, pose.getShownPanX(), EPSILON);
        assertEquals(StagePose.PAN_LIMIT, pose.getShownPanY(), EPSILON);
        pose.reset();
        settle(pose);
        assertEquals(0.0F, pose.getShownPanX(), EPSILON);
    }

    @Test
    public void theFollowEasesOutInsteadOfSnapping() {
        StagePose pose = new StagePose();
        float previous = Float.MAX_VALUE;
        for (float turn = StagePose.HEAD_FOLLOW_LIMIT; turn <= 130.0F; turn += 5.0F) {
            StagePose turned = new StagePose();
            turned.drag(turn / StagePose.DEGREES_PER_DRAG_PIXEL, 0.0F);
            turned.advance(1L);
            float follow = Math.abs(turned.headYawToward(0.0F));
            assertTrue("turn " + turn, follow <= previous + EPSILON);
            previous = follow;
        }
        assertEquals(0.0F, previous, EPSILON);
    }
}
