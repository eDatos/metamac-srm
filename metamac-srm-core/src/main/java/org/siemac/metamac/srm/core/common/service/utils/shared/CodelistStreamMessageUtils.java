package org.siemac.metamac.srm.core.common.service.utils.shared;

import org.siemac.metamac.srm.core.code.enume.domain.AccessTypeEnum;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;

// This class is GWT translatable: it must not depend on Spring, Hibernate or org.apache.commons.lang.
public class CodelistStreamMessageUtils {

    private CodelistStreamMessageUtils() {
    }

    // Public codelists are sent when published internally or externally; restricted ones only when published internally
    public static boolean canSendCodelistStreamMessage(AccessTypeEnum accessType, ProcStatusEnum procStatus) {
        if (AccessTypeEnum.PUBLIC.equals(accessType)) {
            return ProcStatusEnum.INTERNALLY_PUBLISHED.equals(procStatus) || ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(procStatus);
        }
        if (AccessTypeEnum.RESTRICTED.equals(accessType)) {
            return ProcStatusEnum.INTERNALLY_PUBLISHED.equals(procStatus);
        }
        return false;
    }
}
