package org.siemac.metamac.srm.web.server.handlers.dsd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.runners.MockitoJUnitRunner;
import org.siemac.metamac.core.common.dto.ExternalItemDto;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.ProcStatus;
import org.siemac.metamac.srm.core.base.dto.LifeCycleDto;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.enume.domain.StreamMessageStatusEnum;
import org.siemac.metamac.srm.core.facade.serviceapi.SrmCoreServiceFacade;
import org.siemac.metamac.srm.core.serviceimpl.result.ResourceVersionPublicationResult;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionResult;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.shared.WebMessageExceptionsConstants;
import org.siemac.metamac.web.common.server.utils.WebTranslateExceptions;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

/**
 * Pure Mockito unit tests, no Spring context. {@link DsdProcStatusTransitionExecutor} receives the {@link ServiceContext} as a parameter instead of reading it from a static holder, which is what
 * makes it testable without a servlet request.
 */
@RunWith(MockitoJUnitRunner.class)
public class DsdProcStatusTransitionExecutorTest {

    private static final String DSD_URN        = "urn:sdmx:org.sdmx.infomodel.datastructure.DataStructure=TEST:DSD(01.000)";
    private static final String OPERATION_CODE = "OPERATION01";

    @Mock
    private SrmCoreServiceFacade      srmCoreServiceFacade;

    @Mock
    private WebTranslateExceptions    webTranslateExceptions;

    @Mock
    private NoticesRestInternalFacade noticesRestInternalFacade;

    @InjectMocks
    private DsdProcStatusTransitionExecutor executor;

    @Test
    public void testExecuteValidationRejectedWithStaleProcStatusThrowsWrongProcStatus() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.INTERNALLY_PUBLISHED);

        try {
            executor.execute(serviceContext(), dsd, ProcStatusEnum.VALIDATION_REJECTED, null, Collections.<String, Operation> emptyMap());
            fail("A DSD whose status is no longer PRODUCTION_VALIDATION or DIFFUSION_VALIDATION must not be silently accepted as rejected");
        } catch (MetamacWebException e) {
            assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION, e.getWebExceptionItems().get(0).getCode());
        }
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).rejectDataStructureDefinitionProductionValidation(Mockito.any(ServiceContext.class), Mockito.anyString());
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).rejectDataStructureDefinitionDiffusionValidation(Mockito.any(ServiceContext.class), Mockito.anyString());
    }

    @Test
    public void testExecuteToStateWithNoActionThrowsWrongProcStatus() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.DRAFT);

        try {
            executor.execute(serviceContext(), dsd, ProcStatusEnum.DRAFT, null, Collections.<String, Operation> emptyMap());
            fail("No transition leads back to DRAFT; this must be reported instead of returning an empty result that the caller cannot tell apart from a success");
        } catch (MetamacWebException e) {
            assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION, e.getWebExceptionItems().get(0).getCode());
        }
        Mockito.verifyZeroInteractions(srmCoreServiceFacade);
    }

    @Test
    public void testExecuteValidationRejectedFromProductionValidation() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.PRODUCTION_VALIDATION);
        DataStructureDefinitionMetamacDto rejectedDsd = buildDsd(ProcStatusEnum.VALIDATION_REJECTED);
        ServiceContext serviceContext = serviceContext();
        Mockito.when(srmCoreServiceFacade.rejectDataStructureDefinitionProductionValidation(serviceContext, DSD_URN)).thenReturn(rejectedDsd);

        ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> result = executor.execute(serviceContext, dsd, ProcStatusEnum.VALIDATION_REJECTED, null,
                Collections.<String, Operation> emptyMap());

        assertSame(rejectedDsd, result.getUpdatedResource());
        assertFalse(result.hasStreamMessageException());
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).rejectDataStructureDefinitionDiffusionValidation(Mockito.any(ServiceContext.class), Mockito.anyString());
    }

    @Test
    public void testExecuteValidationRejectedFromDiffusionValidation() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.DIFFUSION_VALIDATION);
        DataStructureDefinitionMetamacDto rejectedDsd = buildDsd(ProcStatusEnum.VALIDATION_REJECTED);
        ServiceContext serviceContext = serviceContext();
        Mockito.when(srmCoreServiceFacade.rejectDataStructureDefinitionDiffusionValidation(serviceContext, DSD_URN)).thenReturn(rejectedDsd);

        ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> result = executor.execute(serviceContext, dsd, ProcStatusEnum.VALIDATION_REJECTED, null,
                Collections.<String, Operation> emptyMap());

        assertSame(rejectedDsd, result.getUpdatedResource());
        assertFalse(result.hasStreamMessageException());
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).rejectDataStructureDefinitionProductionValidation(Mockito.any(ServiceContext.class), Mockito.anyString());
    }

    @Test
    public void testExecutePublishExternallyWithOperationNotExternallyPublishedThrowsAndDoesNotPublish() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsdWithOperation(ProcStatusEnum.INTERNALLY_PUBLISHED, OPERATION_CODE);
        Operation operation = new Operation();
        operation.setProcStatus(ProcStatus.INTERNALLY_PUBLISHED);
        Map<String, Operation> operationsByCode = new HashMap<String, Operation>();
        operationsByCode.put(OPERATION_CODE, operation);

        try {
            executor.execute(serviceContext(), dsd, ProcStatusEnum.EXTERNALLY_PUBLISHED, null, operationsByCode);
            fail("A DSD cannot be externally published while its statistical operation is not");
        } catch (MetamacWebException e) {
            assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_RELATED_OPERATION_NOT_EXTERNALLY_PUBLISHED, e.getWebExceptionItems().get(0).getCode());
        }
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).publishDataStructureDefinitionExternally(Mockito.any(ServiceContext.class), Mockito.anyString());
    }

    @Test
    public void testExecutePublishExternallyWithUnresolvedOperationThrowsAsIfNotPublished() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsdWithOperation(ProcStatusEnum.INTERNALLY_PUBLISHED, OPERATION_CODE);

        try {
            // null map: the operation could not be read, which must be treated the same as "not externally published", not as a different, unrelated failure
            executor.execute(serviceContext(), dsd, ProcStatusEnum.EXTERNALLY_PUBLISHED, null, null);
            fail("An operation that could not be resolved must be treated the same as one that is not externally published");
        } catch (MetamacWebException e) {
            assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_RELATED_OPERATION_NOT_EXTERNALLY_PUBLISHED, e.getWebExceptionItems().get(0).getCode());
        }
        Mockito.verify(srmCoreServiceFacade, Mockito.never()).publishDataStructureDefinitionExternally(Mockito.any(ServiceContext.class), Mockito.anyString());
    }

    @Test
    public void testExecutePublishExternallyWithoutStatisticalOperationSkipsTheCheck() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.INTERNALLY_PUBLISHED);
        DataStructureDefinitionMetamacDto publishedDsd = buildDsd(ProcStatusEnum.EXTERNALLY_PUBLISHED);
        ServiceContext serviceContext = serviceContext();
        Mockito.when(srmCoreServiceFacade.publishDataStructureDefinitionExternally(serviceContext, DSD_URN))
                .thenReturn(new ResourceVersionPublicationResult<DataStructureDefinitionMetamacDto>(StreamMessageStatusEnum.SENT, null, publishedDsd));

        ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> result = executor.execute(serviceContext, dsd, ProcStatusEnum.EXTERNALLY_PUBLISHED, null, null);

        assertSame(publishedDsd, result.getUpdatedResource());
        assertFalse(result.hasStreamMessageException());
    }

    @Test
    public void testExecutePublishInternallyWithStreamMessageFailureKeepsTheUpdatedResource() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd(ProcStatusEnum.PRODUCTION_VALIDATION);
        DataStructureDefinitionMetamacDto publishedDsd = buildDsd(ProcStatusEnum.INTERNALLY_PUBLISHED);
        ServiceContext serviceContext = serviceContext();
        // Result.groupExceptions() reads getMainException().getExceptionItems() with no null check: a FAILED result with an empty exception list NPEs, so the fixture needs at least one item
        Mockito.when(srmCoreServiceFacade.publishDataStructureDefinitionInternally(serviceContext, DSD_URN, null))
                .thenReturn(new ResourceVersionPublicationResult<DataStructureDefinitionMetamacDto>(StreamMessageStatusEnum.FAILED, streamMessageFailure("exception.srm.kafka_error"), publishedDsd));

        ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> result = executor.execute(serviceContext, dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, null,
                Collections.<String, Operation> emptyMap());

        assertSame(publishedDsd, result.getUpdatedResource());
        assertTrue(result.hasStreamMessageException());
        assertEquals("exception.srm.kafka_error", result.getStreamMessageException().getWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testCreatePublicationNotificationRoutesInternalPublication() throws Exception {
        List<DataStructureDefinitionMetamacDto> publishedDsds = Collections.singletonList(buildDsd(ProcStatusEnum.INTERNALLY_PUBLISHED));
        ServiceContext serviceContext = serviceContext();

        executor.createPublicationNotification(serviceContext, publishedDsds, ProcStatusEnum.INTERNALLY_PUBLISHED);

        Mockito.verify(noticesRestInternalFacade).createInternalPublicationNotificationForDsds(serviceContext, publishedDsds);
        Mockito.verify(noticesRestInternalFacade, Mockito.never()).createExternalPublicationNotificationForDsds(Mockito.any(ServiceContext.class),
                Mockito.anyListOf(DataStructureDefinitionMetamacDto.class));
    }

    @Test
    public void testCreatePublicationNotificationRoutesExternalPublication() throws Exception {
        List<DataStructureDefinitionMetamacDto> publishedDsds = Collections.singletonList(buildDsd(ProcStatusEnum.EXTERNALLY_PUBLISHED));
        ServiceContext serviceContext = serviceContext();

        executor.createPublicationNotification(serviceContext, publishedDsds, ProcStatusEnum.EXTERNALLY_PUBLISHED);

        Mockito.verify(noticesRestInternalFacade).createExternalPublicationNotificationForDsds(serviceContext, publishedDsds);
        Mockito.verify(noticesRestInternalFacade, Mockito.never()).createInternalPublicationNotificationForDsds(Mockito.any(ServiceContext.class),
                Mockito.anyListOf(DataStructureDefinitionMetamacDto.class));
    }

    @Test
    public void testCreatePublicationNotificationIsNoOpForOtherStatuses() throws Exception {
        List<DataStructureDefinitionMetamacDto> dsds = Collections.singletonList(buildDsd(ProcStatusEnum.DRAFT));

        executor.createPublicationNotification(serviceContext(), dsds, ProcStatusEnum.DRAFT);

        Mockito.verifyZeroInteractions(noticesRestInternalFacade);
    }

    // ------------------------------------------------------------------------------------------------------------
    // FIXTURES
    // ------------------------------------------------------------------------------------------------------------

    private ServiceContext serviceContext() {
        return new ServiceContext("TEST_USER", "TEST_SESSION", "SRM_WEB");
    }

    private DataStructureDefinitionMetamacDto buildDsd(ProcStatusEnum currentProcStatus) {
        DataStructureDefinitionMetamacDto dsd = new DataStructureDefinitionMetamacDto();
        dsd.setUrn(DSD_URN);
        dsd.setLifeCycle(new LifeCycleDto(currentProcStatus));
        return dsd;
    }

    private DataStructureDefinitionMetamacDto buildDsdWithOperation(ProcStatusEnum currentProcStatus, String operationCode) {
        DataStructureDefinitionMetamacDto dsd = buildDsd(currentProcStatus);
        ExternalItemDto statisticalOperation = new ExternalItemDto();
        statisticalOperation.setCode(operationCode);
        dsd.setStatisticalOperation(statisticalOperation);
        return dsd;
    }

    private List<MetamacException> streamMessageFailure(String exceptionCode) {
        MetamacExceptionItem item = new MetamacExceptionItem();
        item.setCode(exceptionCode);
        List<MetamacExceptionItem> items = new ArrayList<MetamacExceptionItem>();
        items.add(item);
        List<MetamacException> exceptions = new ArrayList<MetamacException>();
        exceptions.add(new MetamacException(items));
        return exceptions;
    }
}
