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

    // ------------------------------------------------------------------------------------------------------------
    // PREDICATES — "may a resource in this state perform this action?"
    // ------------------------------------------------------------------------------------------------------------

    public static boolean canSendToProductionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION, procStatus);
    }

    public static boolean canSendToDiffusionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION, procStatus);
    }

    /**
     * Rejecting a validation is a single action reachable from two source states, so the two halves are only of interest from inside: the caller asks whether the rejection is legal and the server
     * resolves which of the two applies by reading the current state of the resource.
     */
    public static boolean canRejectValidation(ProcStatusEnum procStatus) {
        return canRejectProductionValidation(procStatus) || canRejectDiffusionValidation(procStatus);
    }

    private static boolean canRejectProductionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION, procStatus);
    }

    private static boolean canRejectDiffusionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION, procStatus);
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

    public static ProcStatusEnum[] getProcStatusToPublishInternally() {
        return copyOf(PROC_STATUS_TO_PUBLISH_INTERNALLY);
    }

    public static ProcStatusEnum[] getProcStatusToPublishExternally() {
        return copyOf(PROC_STATUS_TO_PUBLISH_EXTERNALLY);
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

}
