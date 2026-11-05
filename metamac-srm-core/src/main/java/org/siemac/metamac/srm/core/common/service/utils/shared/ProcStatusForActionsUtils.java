package org.siemac.metamac.srm.core.common.service.utils.shared;

import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;

// This class is GWT translatable: it must not depend on Spring, Hibernate or org.apache.commons.lang.
public class ProcStatusForActionsUtils {

    private static final ProcStatusEnum[] PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION = {ProcStatusEnum.DRAFT, ProcStatusEnum.VALIDATION_REJECTED};
    private static final ProcStatusEnum[] PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION  = {ProcStatusEnum.PRODUCTION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_REJECT_PRODUCTION_VALIDATION  = {ProcStatusEnum.PRODUCTION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_REJECT_DIFFUSION_VALIDATION   = {ProcStatusEnum.DIFFUSION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_PUBLISH_INTERNALLY            = {ProcStatusEnum.DIFFUSION_VALIDATION};
    private static final ProcStatusEnum[] PROC_STATUS_TO_PUBLISH_EXTERNALLY            = {ProcStatusEnum.INTERNALLY_PUBLISHED};

    public static boolean canSendToProductionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_PRODUCTION_VALIDATION, procStatus);
    }

    public static boolean canSendToDiffusionValidation(ProcStatusEnum procStatus) {
        return contains(PROC_STATUS_TO_SEND_TO_DIFFUSION_VALIDATION, procStatus);
    }

    // Kept as two private checks instead of merging the arrays: the server needs to tell apart which of the two source states applies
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

    // org.apache.commons.lang.ArrayUtils is not GWT translatable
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
