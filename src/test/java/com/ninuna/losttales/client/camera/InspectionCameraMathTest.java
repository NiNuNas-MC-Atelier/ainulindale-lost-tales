package com.ninuna.losttales.client.camera;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class InspectionCameraMathTest {

    private static final double EPSILON = 0.0001D;

    @Test
    public void aSubjectFillingHalfTheScreenStandsAtTheExpectedDistance() {
        assertEquals(1.8D, InspectionCameraMath.distanceFor(1.8D, 0.5D, 90.0D, 1.0D),
                EPSILON);
    }

    @Test
    public void zoomBringsTheCameraNearerInProportion() {
        double base = InspectionCameraMath.distanceFor(1.8D, 0.5D, 70.0D, 1.0D);
        assertEquals(base / 2.0D, InspectionCameraMath.distanceFor(1.8D, 0.5D, 70.0D, 2.0D),
                EPSILON);
    }

    @Test
    public void theDistanceStaysWithinItsBounds() {
        assertEquals(InspectionCameraMath.MIN_DISTANCE,
                InspectionCameraMath.distanceFor(0.5D, 0.9D, 110.0D, 100.0D), EPSILON);
        assertEquals(InspectionCameraMath.MAX_DISTANCE,
                InspectionCameraMath.distanceFor(3.0D, 0.05D, 30.0D, 0.1D), EPSILON);
    }

    @Test
    public void nonsenseInputsFallBackRatherThanExploding() {
        double sane = InspectionCameraMath.distanceFor(1.8D, 0.5D, 70.0D, 1.0D);
        assertEquals(sane, InspectionCameraMath.distanceFor(0.0D, 0.0D, Double.NaN, 0.0D),
                EPSILON);
    }

    @Test
    public void aSubjectWantedOnTheRightHasTheCameraStepLeft() {
        double side = InspectionCameraMath.sideOffsetFor(4.0D, 90.0D, 2.0D, 0.5D);
        assertEquals(-4.0D, side, EPSILON);
        assertEquals(0.0D, InspectionCameraMath.sideOffsetFor(4.0D, 90.0D, 2.0D, 0.0D),
                EPSILON);
    }

    @Test
    public void aSubjectWantedLowerHasTheCameraRise() {
        assertTrue(InspectionCameraMath.verticalOffsetFor(4.0D, 90.0D, -0.25D) > 0.0D);
        assertEquals(-1.0D, InspectionCameraMath.verticalOffsetFor(4.0D, 90.0D, 0.25D),
                EPSILON);
    }

    @Test
    public void thePivotDropsFromTheEyeToTheMiddleOfTheBody() {
        assertEquals(1.62D - 0.9D, InspectionCameraMath.pivotDropBelowEye(1.8D, 1.62D, 0.5D),
                EPSILON);
        assertEquals(0.0D, InspectionCameraMath.pivotDropBelowEye(1.8D, 1.62D, 0.9D),
                EPSILON);
        assertTrue(InspectionCameraMath.pivotDropBelowEye(1.8D, 1.62D, 1.0D) < 0.0D);
        assertTrue(InspectionCameraMath.pivotDropBelowEye(1.2D, 1.05D, 0.5D)
                < InspectionCameraMath.pivotDropBelowEye(1.8D, 1.62D, 0.5D));
    }

    @Test
    public void pixelsMapToNormalisedScreenPositions() {
        assertEquals(0.0D, InspectionCameraMath.screenX(200.0D, 400.0D), EPSILON);
        assertEquals(1.0D, InspectionCameraMath.screenX(400.0D, 400.0D), EPSILON);
        assertEquals(-1.0D, InspectionCameraMath.screenX(0.0D, 400.0D), EPSILON);
        assertEquals(1.0D, InspectionCameraMath.screenY(0.0D, 300.0D), EPSILON);
        assertEquals(-1.0D, InspectionCameraMath.screenY(300.0D, 300.0D), EPSILON);
        assertEquals(0.0D, InspectionCameraMath.screenX(50.0D, 0.0D), EPSILON);
    }
}
