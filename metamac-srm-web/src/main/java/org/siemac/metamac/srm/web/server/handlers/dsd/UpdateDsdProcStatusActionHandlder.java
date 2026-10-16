package org.siemac.metamac.srm.web.server.handlers.dsd;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionResult;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.server.rest.StatisticalOperationsRestInternalFacade;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdProcStatusAction;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdProcStatusResult;
import org.siemac.metamac.web.common.server.ServiceContextHolder;
import org.siemac.metamac.web.common.server.handlers.SecurityActionHandler;
import org.siemac.metamac.web.common.server.utils.WebExceptionUtils;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.gwtplatform.dispatch.shared.ActionException;

@Component
public class UpdateDsdProcStatusActionHandlder extends SecurityActionHandler<UpdateDsdProcStatusAction, UpdateDsdProcStatusResult> {

    @Autowired
    private StatisticalOperationsRestInternalFacade statisticalOperationsRestInternalFacade;

    @Autowired
    private NoticesRestInternalFacade               noticesRestInternalFacade;

    @Autowired
    private DsdProcStatusTransitionExecutor         dsdProcStatusTransitionExecutor;

    public UpdateDsdProcStatusActionHandlder() {
        super(UpdateDsdProcStatusAction.class);
    }

    @Override
    public UpdateDsdProcStatusResult executeSecurityAction(UpdateDsdProcStatusAction action) throws ActionException {
        try {

            ServiceContext serviceContext = ServiceContextHolder.getCurrentServiceContext();

            DataStructureDefinitionMetamacDto dsdToUpdateStatus = action.getDataStructureDefinitionMetamacDtoToUpdateStatus();
            ProcStatusEnum nextProcStatus = action.getNextProcStatus();

            Map<String, Operation> operationsByCode = retrieveOperationsByCode(serviceContext, dsdToUpdateStatus, nextProcStatus);

            ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> transitionResult = dsdProcStatusTransitionExecutor.execute(serviceContext, dsdToUpdateStatus, nextProcStatus,
                    action.getForceLatestFinal(), operationsByCode);

            DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto = transitionResult.getUpdatedResource();
            MetamacWebException notificationException = notifyPublication(serviceContext, dataStructureDefinitionMetamacDto, nextProcStatus, transitionResult.getStreamMessageException());

            if (notificationException != null) {
                return new UpdateDsdProcStatusResult.Builder(dataStructureDefinitionMetamacDto).notificationException(notificationException).build();
            }
            return new UpdateDsdProcStatusResult(dataStructureDefinitionMetamacDto);
        } catch (MetamacException e) {
            throw WebExceptionUtils.createMetamacWebException(e);
        }
    }

    /**
     * The statistical operation is only needed to publish externally, so it is not read for any other transition.
     */
    private Map<String, Operation> retrieveOperationsByCode(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus, ProcStatusEnum nextProcStatus)
            throws MetamacWebException {
        if (!ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus) || dsdToUpdateStatus.getStatisticalOperation() == null) {
            return Collections.emptyMap();
        }
        String operationCode = dsdToUpdateStatus.getStatisticalOperation().getCode();
        Map<String, Operation> operationsByCode = new HashMap<String, Operation>();
        operationsByCode.put(operationCode, statisticalOperationsRestInternalFacade.retrieveOperation(serviceContext, operationCode));
        return operationsByCode;
    }

    /**
     * Notifies the publication, if the transition was one, and returns everything the user has to be warned about: the Kafka messaging failure reported by the executor plus any failure of the
     * notification itself. Returns <code>null</code> when there is nothing to report.
     */
    private MetamacWebException notifyPublication(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto, ProcStatusEnum nextProcStatus,
            MetamacWebException streamMessageException) {

        boolean publishedInternally = ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus);
        boolean publishedExternally = ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus);
        if (!publishedInternally && !publishedExternally) {
            return null;
        }

        MetamacWebException notificationException = streamMessageException;
        try {
            if (publishedInternally) {
                noticesRestInternalFacade.createInternalPublicationNotification(serviceContext, dataStructureDefinitionMetamacDto, TypeExternalArtefactsEnum.DATASTRUCTURE);
            } else {
                noticesRestInternalFacade.createExternalPublicationNotification(serviceContext, dataStructureDefinitionMetamacDto, TypeExternalArtefactsEnum.DATASTRUCTURE);
            }
        } catch (MetamacWebException e) {
            if (notificationException == null) {
                return e;
            }
            notificationException.getWebExceptionItems().addAll(e.getWebExceptionItems());
        }

        if (streamMessageException != null) {
            try {
                noticesRestInternalFacade.createStreamMessageErrorNotification(serviceContext, dataStructureDefinitionMetamacDto, TypeExternalArtefactsEnum.DATASTRUCTURE);
            } catch (MetamacWebException e) {
                notificationException.getWebExceptionItems().addAll(e.getWebExceptionItems());
            }
        }

        return notificationException;
    }
}
