package org.siemac.metamac.srm.web.server.handlers.dsd;

import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.web.server.handlers.BulkOperationOutcome;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionExecutor;
import org.siemac.metamac.srm.web.server.handlers.UpdateResourcesProcStatusBaseActionHandler;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusAction;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.gwtplatform.dispatch.shared.ActionException;

/**
 * Bulk life cycle transition over several DSDs. All the work is in the base handler; this only wires the DSD executor and builds the DSD result.
 */
@Component
public class UpdateDsdsProcStatusActionHandler
        extends
            UpdateResourcesProcStatusBaseActionHandler<UpdateDsdsProcStatusAction, UpdateDsdsProcStatusResult, DataStructureDefinitionMetamacDto> {

    @Autowired
    private DsdProcStatusTransitionExecutor dsdProcStatusTransitionExecutor;

    public UpdateDsdsProcStatusActionHandler() {
        super(UpdateDsdsProcStatusAction.class);
    }

    @Override
    protected ResourceProcStatusTransitionExecutor<DataStructureDefinitionMetamacDto> getExecutor() {
        return dsdProcStatusTransitionExecutor;
    }

    @Override
    public UpdateDsdsProcStatusResult executeSecurityAction(UpdateDsdsProcStatusAction action) throws ActionException {
        BulkOperationOutcome outcome = executeTransitions(action.getUrns(), action.getNextProcStatus(), action.getForceLatestFinal());

        return new UpdateDsdsProcStatusResult.Builder(outcome.getUpdatedUrns()).failuresException(outcome.getFailuresException())
                .notificationException(outcome.getNotificationException()).build();
    }
}
