package org.siemac.metamac.srm.core.common.service.utils.shared;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;

public class ProcStatusForActionsUtilsTest {

    // ------------------------------------------------------------------------------------------------------------
    // SOURCE STATES — pinned to the values LifeCycleImpl declared before the table was extracted
    // ------------------------------------------------------------------------------------------------------------

    @Test
    public void getProcStatusToSendToProductionValidationTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.DRAFT, ProcStatusEnum.VALIDATION_REJECTED}, ProcStatusForActionsUtils.getProcStatusToSendToProductionValidation());
    }

    @Test
    public void getProcStatusToSendToDiffusionValidationTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.PRODUCTION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusToSendToDiffusionValidation());
    }

    @Test
    public void getProcStatusToRejectProductionValidationTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.PRODUCTION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusToRejectProductionValidation());
    }

    @Test
    public void getProcStatusToRejectDiffusionValidationTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.DIFFUSION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusToRejectDiffusionValidation());
    }

    @Test
    public void getProcStatusToPublishInternallyTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.DIFFUSION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusToPublishInternally());
    }

    @Test
    public void getProcStatusToPublishExternallyTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.INTERNALLY_PUBLISHED}, ProcStatusForActionsUtils.getProcStatusToPublishExternally());
    }

    @Test
    public void getProcStatusToRejectValidationTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.PRODUCTION_VALIDATION, ProcStatusEnum.DIFFUSION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusToRejectValidation());
    }

    /**
     * The arrays are shared static state: a caller must never be able to corrupt the table for everybody else.
     */
    @Test
    public void getProcStatusReturnsDefensiveCopyTest() {
        ProcStatusEnum[] procStatus = ProcStatusForActionsUtils.getProcStatusToPublishExternally();
        procStatus[0] = ProcStatusEnum.DRAFT;

        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.INTERNALLY_PUBLISHED}, ProcStatusForActionsUtils.getProcStatusToPublishExternally());
        assertTrue(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.DRAFT));
    }

    // ------------------------------------------------------------------------------------------------------------
    // PREDICATES
    // ------------------------------------------------------------------------------------------------------------

    /**
     * DRAFT and VALIDATION_REJECTED are equivalent for this action: both are legal source states.
     */
    @Test
    public void canSendToProductionValidationTest() {
        assertTrue(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.DRAFT));
        assertTrue(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.VALIDATION_REJECTED));

        assertFalse(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.DIFFUSION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canSendToProductionValidation(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    @Test
    public void canSendToDiffusionValidationTest() {
        assertTrue(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.PRODUCTION_VALIDATION));

        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.DRAFT));
        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.VALIDATION_REJECTED));
        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.DIFFUSION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    @Test
    public void canRejectProductionValidationTest() {
        assertTrue(ProcStatusForActionsUtils.canRejectProductionValidation(ProcStatusEnum.PRODUCTION_VALIDATION));

        assertFalse(ProcStatusForActionsUtils.canRejectProductionValidation(ProcStatusEnum.DIFFUSION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canRejectProductionValidation(ProcStatusEnum.DRAFT));
    }

    @Test
    public void canRejectDiffusionValidationTest() {
        assertTrue(ProcStatusForActionsUtils.canRejectDiffusionValidation(ProcStatusEnum.DIFFUSION_VALIDATION));

        assertFalse(ProcStatusForActionsUtils.canRejectDiffusionValidation(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canRejectDiffusionValidation(ProcStatusEnum.DRAFT));
    }

    /**
     * A single action reachable from the two validation states: the server resolves which rejection to apply from the current state of the resource.
     */
    @Test
    public void canRejectValidationTest() {
        assertTrue(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertTrue(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.DIFFUSION_VALIDATION));

        assertFalse(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.DRAFT));
        assertFalse(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.VALIDATION_REJECTED));
        assertFalse(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canRejectValidation(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    @Test
    public void canPublishInternallyTest() {
        assertTrue(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.DIFFUSION_VALIDATION));

        assertFalse(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.DRAFT));
        assertFalse(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.VALIDATION_REJECTED));
        assertFalse(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canPublishInternally(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    @Test
    public void canPublishExternallyTest() {
        assertTrue(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.DRAFT));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.VALIDATION_REJECTED));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.DIFFUSION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    @Test
    public void predicatesAreNullSafeTest() {
        assertFalse(ProcStatusForActionsUtils.canSendToProductionValidation(null));
        assertFalse(ProcStatusForActionsUtils.canSendToDiffusionValidation(null));
        assertFalse(ProcStatusForActionsUtils.canRejectProductionValidation(null));
        assertFalse(ProcStatusForActionsUtils.canRejectDiffusionValidation(null));
        assertFalse(ProcStatusForActionsUtils.canRejectValidation(null));
        assertFalse(ProcStatusForActionsUtils.canPublishInternally(null));
        assertFalse(ProcStatusForActionsUtils.canPublishExternally(null));
    }

    // ------------------------------------------------------------------------------------------------------------
    // LOOKUP BY TARGET STATE
    // ------------------------------------------------------------------------------------------------------------

    @Test
    public void getProcStatusForTransitionToTest() {
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.DRAFT, ProcStatusEnum.VALIDATION_REJECTED},
                ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.PRODUCTION_VALIDATION));
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.PRODUCTION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.DIFFUSION_VALIDATION));
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.PRODUCTION_VALIDATION, ProcStatusEnum.DIFFUSION_VALIDATION},
                ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.VALIDATION_REJECTED));
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.DIFFUSION_VALIDATION}, ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertArrayEquals(new ProcStatusEnum[]{ProcStatusEnum.INTERNALLY_PUBLISHED}, ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.EXTERNALLY_PUBLISHED));
    }

    /**
     * No transition leads back to DRAFT, and an unknown target must not blow up: callers get an empty array, never null.
     */
    @Test
    public void getProcStatusForTransitionToWithoutTransitionTest() {
        assertEquals(0, ProcStatusForActionsUtils.getProcStatusForTransitionTo(ProcStatusEnum.DRAFT).length);
        assertEquals(0, ProcStatusForActionsUtils.getProcStatusForTransitionTo(null).length);
    }

    @Test
    public void canChangeProcStatusToTest() {
        assertTrue(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.DRAFT, ProcStatusEnum.PRODUCTION_VALIDATION));
        assertTrue(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.VALIDATION_REJECTED, ProcStatusEnum.PRODUCTION_VALIDATION));
        assertTrue(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.PRODUCTION_VALIDATION, ProcStatusEnum.VALIDATION_REJECTED));
        assertTrue(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.DIFFUSION_VALIDATION, ProcStatusEnum.VALIDATION_REJECTED));

        assertFalse(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.DRAFT, ProcStatusEnum.INTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.EXTERNALLY_PUBLISHED, ProcStatusEnum.EXTERNALLY_PUBLISHED));
        assertFalse(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.INTERNALLY_PUBLISHED, ProcStatusEnum.DRAFT));
        assertFalse(ProcStatusForActionsUtils.canChangeProcStatusTo(null, ProcStatusEnum.PRODUCTION_VALIDATION));
        assertFalse(ProcStatusForActionsUtils.canChangeProcStatusTo(ProcStatusEnum.DRAFT, null));
    }
}
