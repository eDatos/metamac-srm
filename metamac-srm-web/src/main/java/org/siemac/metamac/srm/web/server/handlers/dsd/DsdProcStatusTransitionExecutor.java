package org.siemac.metamac.srm.web.server.handlers.dsd;

import java.io.Serializable;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.util.ServiceContextUtils;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.ProcStatus;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.facade.serviceapi.SrmCoreServiceFacade;
import org.siemac.metamac.srm.core.serviceimpl.result.ResourceVersionPublicationResult;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionExecutor;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionResult;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.shared.WebMessageExceptionsConstants;
import org.siemac.metamac.web.common.server.utils.WebExceptionUtils;
import org.siemac.metamac.web.common.server.utils.WebTranslateExceptions;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Life cycle transition of a single DSD, extracted from the individual action handler so that both the individual flow and the bulk operation share exactly the same code.
 * <p>
 * Two responsibilities were deliberately moved out of here:
 * </p>
 * <ul>
 * <li>Resolving the statistical operation. The executor receives {@code operationsByCode} already resolved, so the bulk caller can fetch every operation once instead of once per DSD.</li>
 * <li>Sending notifications. The executor only reports what happened; the caller decides whether to notify one by one or grouped.</li>
 * </ul>
 */
@Component
public class DsdProcStatusTransitionExecutor implements ResourceProcStatusTransitionExecutor<DataStructureDefinitionMetamacDto> {

    @Autowired
    private SrmCoreServiceFacade      srmCoreServiceFacade;

    @Autowired
    private WebTranslateExceptions    webTranslateExceptions;

    @Autowired
    private NoticesRestInternalFacade noticesRestInternalFacade;

    @Override
    public DataStructureDefinitionMetamacDto retrieveResourceByUrn(ServiceContext serviceContext, String urn) throws MetamacException {
        return srmCoreServiceFacade.retrieveDataStructureDefinitionByUrn(serviceContext, urn);
    }

    /**
     * The notice of a DSD is narrowed by profile and by the statistical operation of each resource, which is why it does not go through the generic path the other resources use. The facade takes
     * care of splitting a batch that mixes several operations.
     */
    @Override
    public void createPublicationNotification(ServiceContext serviceContext, List<DataStructureDefinitionMetamacDto> publishedDsds, ProcStatusEnum nextProcStatus) throws MetamacWebException {
        if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            noticesRestInternalFacade.createInternalPublicationNotificationForDsds(serviceContext, publishedDsds);
        } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            noticesRestInternalFacade.createExternalPublicationNotificationForDsds(serviceContext, publishedDsds);
        }
    }

    @Override
    public String getStatisticalOperationCode(DataStructureDefinitionMetamacDto dsd) {
        return dsd.getStatisticalOperation() == null ? null : dsd.getStatisticalOperation().getCode();
    }

    @Override
    public TypeExternalArtefactsEnum getResourceType() {
        return TypeExternalArtefactsEnum.DATASTRUCTURE;
    }

    /**
     * Applies the transition to a single DSD.
     *
     * @param serviceContext context of the current request
     * @param dsdToUpdateStatus DSD to move, as it was read before the transition
     * @param nextProcStatus target state of the transition
     * @param forceLatestFinal only meaningful when publishing internally an imported artefact; <code>null</code> leaves the default behaviour
     * @param operationsByCode statistical operations resolved by code, only read when publishing externally
     * @throws MetamacException when the core rejects the transition
     * @throws MetamacWebException when the DSD is not in a state that allows the transition, or its statistical operation is not externally published
     */
    @Override
    public ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> execute(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus,
            ProcStatusEnum nextProcStatus, Boolean forceLatestFinal, Map<String, Operation> operationsByCode) throws MetamacException, MetamacWebException {

        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(nextProcStatus)) {
            return buildResult(srmCoreServiceFacade.sendDataStructureDefinitionToProductionValidation(serviceContext, dsdToUpdateStatus.getUrn()));
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(nextProcStatus)) {
            return buildResult(srmCoreServiceFacade.sendDataStructureDefinitionToDiffusionValidation(serviceContext, dsdToUpdateStatus.getUrn()));
        } else if (ProcStatusEnum.VALIDATION_REJECTED.equals(nextProcStatus)) {
            return rejectValidation(serviceContext, dsdToUpdateStatus);
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return publishInternally(serviceContext, dsdToUpdateStatus, forceLatestFinal);
        } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return publishExternally(serviceContext, dsdToUpdateStatus, operationsByCode);
        }
        // No transition leads to the remaining states. Before the extraction this case returned an empty result that the caller could not tell apart from a success.
        throw wrongProcStatusException(serviceContext, dsdToUpdateStatus);
    }

    /**
     * Rejecting is a single action reachable from the two validation states, so which rejection applies is resolved from the current state of the DSD.
     */
    private ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> rejectValidation(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus)
            throws MetamacException, MetamacWebException {
        ProcStatusEnum procStatus = dsdToUpdateStatus.getLifeCycle().getProcStatus();
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(procStatus)) {
            return buildResult(srmCoreServiceFacade.rejectDataStructureDefinitionProductionValidation(serviceContext, dsdToUpdateStatus.getUrn()));
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(procStatus)) {
            return buildResult(srmCoreServiceFacade.rejectDataStructureDefinitionDiffusionValidation(serviceContext, dsdToUpdateStatus.getUrn()));
        }
        // From the detail page this is unreachable, because the reject button is only shown in those two states. From a list it is reachable whenever the list has gone stale, and before the
        // extraction it fell through silently: no call was made, no error was raised and the caller counted the DSD as updated.
        throw wrongProcStatusException(serviceContext, dsdToUpdateStatus);
    }

    private ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> publishInternally(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus,
            Boolean forceLatestFinal) throws MetamacException {
        ResourceVersionPublicationResult<DataStructureDefinitionMetamacDto> publicationResult = srmCoreServiceFacade.publishDataStructureDefinitionInternally(serviceContext,
                dsdToUpdateStatus.getUrn(), forceLatestFinal);
        return buildPublicationResult(publicationResult);
    }

    private ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> publishExternally(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus,
            Map<String, Operation> operationsByCode) throws MetamacException, MetamacWebException {
        checkRelatedOperationIsExternallyPublished(serviceContext, dsdToUpdateStatus, operationsByCode);
        ResourceVersionPublicationResult<DataStructureDefinitionMetamacDto> publicationResult = srmCoreServiceFacade.publishDataStructureDefinitionExternally(serviceContext,
                dsdToUpdateStatus.getUrn());
        return buildPublicationResult(publicationResult);
    }

    /**
     * A DSD cannot be externally published while its statistical operation is not, so an operation that was not resolved counts as not published.
     */
    private void checkRelatedOperationIsExternallyPublished(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus, Map<String, Operation> operationsByCode)
            throws MetamacWebException {
        String operationCode = getStatisticalOperationCode(dsdToUpdateStatus);
        if (operationCode == null) {
            return;
        }
        Operation operation = operationsByCode == null ? null : operationsByCode.get(operationCode);
        if (operation == null || !ProcStatus.EXTERNALLY_PUBLISHED.equals(operation.getProcStatus())) {
            throw buildMetamacWebException(serviceContext, WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_RELATED_OPERATION_NOT_EXTERNALLY_PUBLISHED);
        }
    }

    private ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> buildResult(DataStructureDefinitionMetamacDto updatedDsd) {
        return new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd);
    }

    private ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> buildPublicationResult(ResourceVersionPublicationResult<DataStructureDefinitionMetamacDto> publicationResult) {
        if (publicationResult.isOk()) {
            return buildResult(publicationResult.getResourceVersion());
        }
        return new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(publicationResult.getResourceVersion(),
                WebExceptionUtils.createMetamacWebException(publicationResult.groupExceptions()));
    }

    private MetamacWebException wrongProcStatusException(ServiceContext serviceContext, DataStructureDefinitionMetamacDto dsdToUpdateStatus) {
        return buildMetamacWebException(serviceContext, WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION, dsdToUpdateStatus.getUrn());
    }

    private MetamacWebException buildMetamacWebException(ServiceContext serviceContext, String exceptionCode, Serializable... parameters) {
        Locale locale = ServiceContextUtils.getLocale(serviceContext);
        String exceptionMessage = webTranslateExceptions.getTranslatedMessage(exceptionCode, locale, parameters);
        return new MetamacWebException(exceptionCode, exceptionMessage);
    }
}
