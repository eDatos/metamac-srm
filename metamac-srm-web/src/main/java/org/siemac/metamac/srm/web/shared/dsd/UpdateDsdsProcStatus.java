package org.siemac.metamac.srm.web.shared.dsd;

import java.util.List;

import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

import com.gwtplatform.dispatch.annotation.GenDispatch;
import com.gwtplatform.dispatch.annotation.In;
import com.gwtplatform.dispatch.annotation.Optional;
import com.gwtplatform.dispatch.annotation.Out;

/**
 * Bulk life cycle transition over several DSDs.
 * <p>
 * The handler never throws a business exception: failures travel inside the result, because it is the only way to report the successes and the failures of the very same request at once.
 * </p>
 */
@GenDispatch(isSecure = false)
public class UpdateDsdsProcStatus {

    @In(1)
    List<String>        urns;

    @In(2)
    ProcStatusEnum      nextProcStatus;

    @Optional
    @In(3)
    Boolean             forceLatestFinal;

    /**
     * URNs that completed the transition, to report "N out of M".
     */
    @Out(1)
    List<String>        updatedUrns;

    /**
     * Tree of failures: one parent item per failed DSD identified by its URN, with the original causes hanging below.
     */
    @Optional
    @Out(2)
    MetamacWebException failuresException;

    /**
     * Warnings about DSDs that did complete the transition: Kafka messaging failures and notification failures.
     */
    @Optional
    @Out(3)
    MetamacWebException notificationException;
}
