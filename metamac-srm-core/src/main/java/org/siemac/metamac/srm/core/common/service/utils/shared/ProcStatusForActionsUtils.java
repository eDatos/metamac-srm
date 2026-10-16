package org.siemac.metamac.srm.core.common.service.utils.shared;

import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;

/**
 * Life cycle transition table, shared by the server and the GWT client.
 * <p>
 * For every life cycle action it declares the source states a resource must be in for that action to be legal. The server consumes it to validate the transition and the client consumes it to decide
 * which buttons to show, so that both sides always agree.
 * </p>
 * <p>
 * This class is GWT translatable: it must not depend on Spring, Hibernate or org.apache.commons.lang.
 * </p>
 */
public class ProcStatusForActionsUtils {

    private static final ProcStatusEnum[] PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION = {ProcStatusEnum.DRAFT, ProcStatusEnum.VALIDATION_REJECTED};
    private static final ProcStatusEnum[] PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION  = {ProcStatusEnum.PRODUCTION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION  = {ProcStatusEnum.PRODUCTION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION   = {ProcStatusEnum.DIFFUSION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_PUBLISH_INTERNALLY            = {ProcStatusEnum.DIFFUSION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_PUBLISH_EXTERNALLY            = {ProcStatusEnum.INTERNALLY_PUBLISHED};
    private static final ProcStatusEnum[] NO_PROC_STATUS                               = {};

    /**
     * Rejecting a validation is a single action reachable from two source states: the server resolves which of the two rejections to apply by reading the current state of the resource.
     */
    private static final ProcStatusEnum[] PROC_STATUS_TO_REJECT_VALIDATION             = concat(PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION, PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION);

    // ------------------------------------------------------------------------------------------------------------
    // PREDICATES — "may a resource in this state perform this action?"
    // ------------------------------------------------------------------------------------------------------------

    public static boolean canSendToProductionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION, procStatus);
    }

    public static boolean canSendToDiffusionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION, procStatus);
    }

    public static boolean canRejectProductionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION, procStatus);
    }

    public static boolean canRejectDiffusionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION, procStatus);
    }

    public static boolean canRejectValidation(ProcStatusEnum procStatus) {
        return canRejectProductionValidation(procStatus) || canRejectDiffusionValidation(procStatus);
    }

    public static boolean canPublishInternally(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_PUBLISH_INTERNALLY, procStatus);
    }

    public static boolean canPublishExternally(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_PUBLISH_EXTERNALLY, procStatus);
    }

    // ------------------------------------------------------------------------------------------------------------
    // SOURCE STATES — for the server side checks
    // ------------------------------------------------------------------------------------------------------------

    public static ProcStatusEnum[] getProcStatusToSendToProductionValidation() {
        return copyOf(PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION);
    }

    public static ProcStatusEnum[] getProcStatusToSendToDiffusionValidation() {
        return copyOf(PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION);
    }

    public static ProcStatusEnum[] getProcStatusToRejectProductionValidation() {
        return copyOf(PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION);
    }

    public static ProcStatusEnum[] getProcStatusToRejectDiffusionValidation() {
        return copyOf(PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION);
    }

    public static ProcStatusEnum[] getProcStatusToRejectValidation() {
        return copyOf(PROC_STATUS_TO_REJECT_VALIDATION);
    }

    public static ProcStatusEnum[] getProcStatusToPublishInternally() {
        return copyOf(PROC_STATUS_TO_PUBLISH_INTERNALLY);
    }

    public static ProcStatusEnum[] getProcStatusToPublishExternally() {
        return copyOf(PROC_STATUS_TO_PUBLISH_EXTERNALLY);
    }

    /**
     * Source states a resource must be in to be moved to the given state. Returns an empty array when no transition leads to it, so callers never have to handle a null.
     *
     * @param nextProcStatus target state of the transition
     */
    public static ProcStatusEnum[] getProcStatusForTransitionTo(ProcStatusEnum nextProcStatus) {
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(nextProcStatus)) {
            return getProcStatusToSendToProductionValidation();
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(nextProcStatus)) {
            return getProcStatusToSendToDiffusionValidation();
        } else if (ProcStatusEnum.VALIDATION_REJECTED.equals(nextProcStatus)) {
            return getProcStatusToRejectValidation();
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return getProcStatusToPublishInternally();
        } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return getProcStatusToPublishExternally();
        }
        return copyOf(NO_PROC_STATUS);
    }

    /**
     * Whether a resource in the given state may be moved to the given state.
     *
     * @param procStatus current state of the resource
     * @param nextProcStatus target state of the transition
     */
    public static boolean canChangeProcStatusTo(ProcStatusEnum procStatus, ProcStatusEnum nextProcStatus) {
        return contains(getProcStatusForTransitionTo(nextProcStatus), procStatus);
    }

    // ------------------------------------------------------------------------------------------------------------
    // ARRAY HELPERS — org.apache.commons.lang.ArrayUtils is not GWT translatable
    // ------------------------------------------------------------------------------------------------------------

    private static boolean contains(ProcStatusEnum[] procStatuses, ProcStatusEnum procStatus) {
        if (procStatus == null) {
            return false;
        }
        for (int i = 0; i < procStatuses.length; i++) {
            if (procStatus.equals(procStatuses[i])) {
                return true;
            }
        }
        return false;
    }

    private static ProcStatusEnum[] copyOf(ProcStatusEnum[] procStatuses) {
        ProcStatusEnum[] copy = new ProcStatusEnum[procStatuses.length];
        System.arraycopy(procStatuses, 0, copy, 0, procStatuses.length);
        return copy;
    }

    private static ProcStatusEnum[] concat(ProcStatusEnum[] first, ProcStatusEnum[] second) {
        ProcStatusEnum[] result = new ProcStatusEnum[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
