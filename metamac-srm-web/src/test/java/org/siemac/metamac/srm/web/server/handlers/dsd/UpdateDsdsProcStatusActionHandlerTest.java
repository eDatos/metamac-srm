package org.siemac.metamac.srm.web.server.handlers.dsd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.runners.MockitoJUnitRunner;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionResult;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.server.rest.StatisticalOperationsRestInternalFacade;
import org.siemac.metamac.srm.web.shared.WebMessageExceptionsConstants;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusAction;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusResult;
import org.siemac.metamac.web.common.server.utils.WebTranslateExceptions;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.siemac.metamac.web.common.shared.exception.MetamacWebExceptionItem;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

/**
 * Pure Mockito unit tests, no Spring context, for the bulk shell in {@link org.siemac.metamac.srm.web.server.handlers.UpdateResourcesProcStatusBaseActionHandler} exercised through its concrete DSD
 * subclass. {@code @InjectMocks} walks the superclass chain in Mockito 1.9.0, so the three {@code @Autowired} fields declared on the abstract base are injected the same way as the one declared on
 * the concrete class.
 * <p>
 * Like {@link UpdateDsdProcStatusActionHandlderTest}, this reads the {@link ServiceContext} from the static {@code ServiceContextHolder}, so {@code @Before}/{@code @After} seed and clear Spring's
 * {@link RequestContextHolder}.
 * </p>
 * <p>
 * The executor itself is mocked: what is under test here is the loop, the best-effort contract, the per-resource server-side guards and the aggregation into {@code failuresException} /
 * {@code notificationException} — not the transition logic, which {@link DsdProcStatusTransitionExecutorTest} already covers.
 * </p>
 */
@RunWith(MockitoJUnitRunner.class)
public class UpdateDsdsProcStatusActionHandlerTest {

    private static final String URN_1 = "urn:sdmx:org.sdmx.infomodel.datastructure.DataStructure=TEST:DSD_1(01.000)";
    private static final String URN_2 = "urn:sdmx:org.sdmx.infomodel.datastructure.DataStructure=TEST:DSD_2(01.000)";

    @Mock
    private WebTranslateExceptions                  webTranslateExceptions;

    @Mock
    private NoticesRestInternalFacade               noticesRestInternalFacade;

    @Mock
    private StatisticalOperationsRestInternalFacade statisticalOperationsRestInternalFacade;

    @Mock
    private DsdProcStatusTransitionExecutor         dsdProcStatusTransitionExecutor;

    @InjectMocks
    private UpdateDsdsProcStatusActionHandler handler;

    @Before
    public void seedRequestContext() {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        HttpSession session = Mockito.mock(HttpSession.class);
        Mockito.when(request.getSession()).thenReturn(session);
        Mockito.when(request.getLocale()).thenReturn(new Locale("es"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @After
    public void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void testNullUrnListReturnsEmptyOutcomeWithoutTouchingTheExecutor() throws Exception {
        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(null, ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertTrue(result.getUpdatedUrns().isEmpty());
        assertNull(result.getFailuresException());
        assertNull(result.getNotificationException());
        Mockito.verifyZeroInteractions(dsdProcStatusTransitionExecutor);
    }

    @Test
    public void testEmptyUrnListReturnsEmptyOutcomeWithoutTouchingTheExecutor() throws Exception {
        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Collections.<String> emptyList(), ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertTrue(result.getUpdatedUrns().isEmpty());
        assertNull(result.getFailuresException());
        assertNull(result.getNotificationException());
        Mockito.verifyZeroInteractions(dsdProcStatusTransitionExecutor);
        Mockito.verifyZeroInteractions(noticesRestInternalFacade);
    }

    @Test
    public void testPartialSuccessKeepsFailuresAndNotificationWarningsAsSeparateTrees() throws Exception {
        DataStructureDefinitionMetamacDto dsd1 = buildDsd(URN_1);
        DataStructureDefinitionMetamacDto updatedDsd1 = buildDsd(URN_1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsd1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_2)))
                .thenThrow(new MetamacException(Collections.singletonList(buildExceptionItem("exception.srm.maintainable_artefact.not_found"))));
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd1), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd1));
        Mockito.doThrow(buildWebException("exception.srm.notices.unreachable")).when(dsdProcStatusTransitionExecutor).createPublicationNotification(Mockito.any(ServiceContext.class),
                Mockito.eq(Collections.singletonList(updatedDsd1)), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Arrays.asList(URN_1, URN_2), ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertEquals(Collections.singletonList(URN_1), result.getUpdatedUrns());
        assertEquals(1, result.getFailuresException().getWebExceptionItems().size());
        assertEquals(WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_INTERNALLY, result.getFailuresException().getWebExceptionItems().get(0).getCode());
        assertEquals(1, result.getNotificationException().getWebExceptionItems().size());
        assertEquals("exception.srm.notices.unreachable", result.getNotificationException().getWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testUnexpectedRuntimeExceptionWhileRetrievingAResourceDoesNotAbortTheBatch() throws Exception {
        DataStructureDefinitionMetamacDto dsd2 = buildDsd(URN_2);
        DataStructureDefinitionMetamacDto updatedDsd2 = buildDsd(URN_2);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenThrow(new RuntimeException("Simulated infrastructure failure"));
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_2))).thenReturn(dsd2);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd2), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd2));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Arrays.asList(URN_1, URN_2), ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertEquals(Collections.singletonList(URN_2), result.getUpdatedUrns());
        // Top level is always the generic per-resource/per-action wrapper identified by URN; the specific reason hangs one level below it.
        MetamacWebExceptionItem parent = result.getFailuresException().getWebExceptionItems().get(0);
        assertEquals(WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_INTERNALLY, parent.getCode());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_IN_BULK, parent.getMetamacWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testUnexpectedRuntimeExceptionDuringTheTransitionDoesNotAbortTheBatch() throws Exception {
        DataStructureDefinitionMetamacDto dsd1 = buildDsd(URN_1);
        DataStructureDefinitionMetamacDto dsd2 = buildDsd(URN_2);
        DataStructureDefinitionMetamacDto updatedDsd2 = buildDsd(URN_2);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsd1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_2))).thenReturn(dsd2);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd1), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenThrow(new RuntimeException("Simulated infrastructure failure"));
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd2), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd2));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Arrays.asList(URN_1, URN_2), ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertEquals(Collections.singletonList(URN_2), result.getUpdatedUrns());
        // Top level is always the generic per-resource/per-action wrapper identified by URN; the specific reason hangs one level below it.
        MetamacWebExceptionItem parent = result.getFailuresException().getWebExceptionItems().get(0);
        assertEquals(WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_INTERNALLY, parent.getCode());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_IN_BULK, parent.getMetamacWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testUnexpectedRuntimeExceptionWhileSendingThePublicationNotificationDoesNotAbortTheBatch() throws Exception {
        DataStructureDefinitionMetamacDto dsd1 = buildDsd(URN_1);
        DataStructureDefinitionMetamacDto updatedDsd1 = buildDsd(URN_1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsd1);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd1), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd1));
        Mockito.doThrow(new RuntimeException("Simulated infrastructure failure")).when(dsdProcStatusTransitionExecutor).createPublicationNotification(Mockito.any(ServiceContext.class),
                Mockito.eq(Collections.singletonList(updatedDsd1)), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Collections.singletonList(URN_1), ProcStatusEnum.INTERNALLY_PUBLISHED));

        // The resource was already transitioned: a notification problem is a warning, not a failure
        assertEquals(Collections.singletonList(URN_1), result.getUpdatedUrns());
        assertNull(result.getFailuresException());
        assertEquals(1, result.getNotificationException().getWebExceptionItems().size());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_SENDING_NOTIFICATION, result.getNotificationException().getWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testUnexpectedRuntimeExceptionWhileSendingTheStreamMessageErrorNotificationDoesNotAbortTheBatch() throws Exception {
        DataStructureDefinitionMetamacDto dsd1 = buildDsd(URN_1);
        DataStructureDefinitionMetamacDto updatedDsd1 = buildDsd(URN_1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsd1);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd1), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd1, buildWebException("exception.srm.stream_message.send_error")));
        Mockito.when(dsdProcStatusTransitionExecutor.getResourceType()).thenReturn(TypeExternalArtefactsEnum.DATASTRUCTURE);
        Mockito.doThrow(new RuntimeException("Simulated infrastructure failure")).when(noticesRestInternalFacade).createStreamMessageErrorNotificationForResources(
                Mockito.any(ServiceContext.class), Mockito.eq(Collections.<MaintainableArtefactDto> singletonList(updatedDsd1)), Mockito.eq(TypeExternalArtefactsEnum.DATASTRUCTURE));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Collections.singletonList(URN_1), ProcStatusEnum.INTERNALLY_PUBLISHED));

        // Two independent warnings: the Kafka messaging error carried by the transition result, and the failure to notify about it
        assertEquals(Collections.singletonList(URN_1), result.getUpdatedUrns());
        assertNull(result.getFailuresException());
        assertEquals(2, result.getNotificationException().getWebExceptionItems().size());
        assertEquals("exception.srm.stream_message.send_error", result.getNotificationException().getWebExceptionItems().get(0).getCode());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_SENDING_NOTIFICATION, result.getNotificationException().getWebExceptionItems().get(1).getCode());
    }

    @Test
    public void testTemporalVersionIsRejectedOnTheServerWithoutCallingTheExecutor() throws Exception {
        DataStructureDefinitionMetamacDto temporalDsd = buildDsd(URN_1);
        temporalDsd.setVersionLogic("01.000_temporal");
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(temporalDsd);

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Collections.singletonList(URN_1), ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertTrue(result.getUpdatedUrns().isEmpty());
        // Top level is always the generic per-resource/per-action wrapper identified by URN; the specific reason hangs one level below it.
        MetamacWebExceptionItem parent = result.getFailuresException().getWebExceptionItems().get(0);
        assertEquals(WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_INTERNALLY, parent.getCode());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_TEMPORAL_VERSION_IN_BULK, parent.getMetamacWebExceptionItems().get(0).getCode());
        Mockito.verify(dsdProcStatusTransitionExecutor, Mockito.never()).execute(Mockito.any(ServiceContext.class), Mockito.eq(temporalDsd), Mockito.any(ProcStatusEnum.class),
                Mockito.eq((Boolean) null), Mockito.anyMap());
    }

    @Test
    public void testUnexpectedNextProcStatusGetsItsOwnExceptionCodeInsteadOfANullOne() throws Exception {
        DataStructureDefinitionMetamacDto dsd1 = buildDsd(URN_1);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsd1);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd1), Mockito.eq(ProcStatusEnum.DRAFT), Mockito.eq((Boolean) null), Mockito.anyMap()))
                .thenThrow(buildWebException(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION));

        // DRAFT is not a legal target of any of the five actions; the client never offers it, but nothing stops it from arriving over GWT-RPC
        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Collections.singletonList(URN_1), ProcStatusEnum.DRAFT));

        assertTrue(result.getUpdatedUrns().isEmpty());
        // Top level is always the generic per-resource/per-action wrapper identified by URN; the specific reason hangs one level below it.
        MetamacWebExceptionItem parent = result.getFailuresException().getWebExceptionItems().get(0);
        assertEquals(WebMessageExceptionsConstants.ERROR_UNEXPECTED_PROC_STATUS_REQUESTED, parent.getCode());
        assertEquals(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION, parent.getMetamacWebExceptionItems().get(0).getCode());
    }

    @Test
    public void testUnreadableStatisticalOperationDoesNotStopTheOtherOperationNorExcludeItsResourceFromTheLoop() throws Exception {
        DataStructureDefinitionMetamacDto dsdOperationA = buildDsd(URN_1);
        DataStructureDefinitionMetamacDto dsdOperationB = buildDsd(URN_2);
        Operation operationB = new Operation();
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_1))).thenReturn(dsdOperationA);
        Mockito.when(dsdProcStatusTransitionExecutor.retrieveResourceByUrn(Mockito.any(ServiceContext.class), Mockito.eq(URN_2))).thenReturn(dsdOperationB);
        Mockito.when(dsdProcStatusTransitionExecutor.getStatisticalOperationCode(dsdOperationA)).thenReturn("OPERATION_A");
        Mockito.when(dsdProcStatusTransitionExecutor.getStatisticalOperationCode(dsdOperationB)).thenReturn("OPERATION_B");
        Mockito.when(statisticalOperationsRestInternalFacade.retrieveOperation(Mockito.any(ServiceContext.class), Mockito.eq("OPERATION_A")))
                .thenThrow(buildWebException("exception.access_control.api.statistical_operations.invocation.unknown"));
        Mockito.when(statisticalOperationsRestInternalFacade.retrieveOperation(Mockito.any(ServiceContext.class), Mockito.eq("OPERATION_B"))).thenReturn(operationB);
        // Realistic stand-in for what the real executor does when its operationsByCode map is missing an entry: DsdProcStatusTransitionExecutorTest already covers that behaviour directly.
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsdOperationA), Mockito.eq(ProcStatusEnum.EXTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap())).thenThrow(buildWebException(WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_RELATED_OPERATION_NOT_EXTERNALLY_PUBLISHED));
        DataStructureDefinitionMetamacDto updatedDsdOperationB = buildDsd(URN_2);
        ArgumentCaptor<Map> operationsByCodeForB = ArgumentCaptor.forClass(Map.class);
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsdOperationB), Mockito.eq(ProcStatusEnum.EXTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                operationsByCodeForB.capture())).thenReturn(new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsdOperationB));

        UpdateDsdsProcStatusResult result = handler.executeSecurityAction(new UpdateDsdsProcStatusAction(Arrays.asList(URN_1, URN_2), ProcStatusEnum.EXTERNALLY_PUBLISHED));

        Mockito.verify(statisticalOperationsRestInternalFacade).retrieveOperation(Mockito.any(ServiceContext.class), Mockito.eq("OPERATION_A"));
        Mockito.verify(statisticalOperationsRestInternalFacade).retrieveOperation(Mockito.any(ServiceContext.class), Mockito.eq("OPERATION_B"));
        Mockito.verify(dsdProcStatusTransitionExecutor).execute(Mockito.any(ServiceContext.class), Mockito.eq(dsdOperationA), Mockito.eq(ProcStatusEnum.EXTERNALLY_PUBLISHED), Mockito.eq((Boolean) null),
                Mockito.anyMap());
        assertFalse("The operation that failed to resolve must not leak into the map used for the other resource", operationsByCodeForB.getValue().containsKey("OPERATION_A"));
        assertTrue(operationsByCodeForB.getValue().containsKey("OPERATION_B"));
        assertEquals(Collections.singletonList(URN_2), result.getUpdatedUrns());
        assertEquals(2, result.getFailuresException().getWebExceptionItems().size());
    }

    // ------------------------------------------------------------------------------------------------------------
    // FIXTURES
    // ------------------------------------------------------------------------------------------------------------

    private DataStructureDefinitionMetamacDto buildDsd(String urn) {
        DataStructureDefinitionMetamacDto dsd = new DataStructureDefinitionMetamacDto();
        dsd.setUrn(urn);
        return dsd;
    }

    private MetamacExceptionItem buildExceptionItem(String code) {
        MetamacExceptionItem item = new MetamacExceptionItem();
        item.setCode(code);
        return item;
    }

    private MetamacWebException buildWebException(String code) {
        return new MetamacWebException(code, code);
    }
}
