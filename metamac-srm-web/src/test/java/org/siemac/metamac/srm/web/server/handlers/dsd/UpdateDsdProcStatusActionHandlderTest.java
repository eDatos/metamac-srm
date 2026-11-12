package org.siemac.metamac.srm.web.server.handlers.dsd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.runners.MockitoJUnitRunner;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.server.handlers.ResourceProcStatusTransitionResult;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.server.rest.StatisticalOperationsRestInternalFacade;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdProcStatusAction;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdProcStatusResult;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Pure Mockito unit tests, no Spring context. Unlike {@link DsdProcStatusTransitionExecutor}, this handler reads the {@link ServiceContext} from the static
 * {@link org.siemac.metamac.web.common.server.ServiceContextHolder}, so {@code @Before}/{@code @After} seed and clear Spring's {@link RequestContextHolder} with a mocked request. Surefire runs this
 * module with forkMode=once, so leaving the ThreadLocal set would leak into every other test.
 * <p>
 * Focused on {@code notifyPublication}: the combinations of a Kafka messaging failure (reported by the executor) and a notification failure (reported by the facade or the executor itself).
 * </p>
 */
@RunWith(MockitoJUnitRunner.class)
public class UpdateDsdProcStatusActionHandlderTest {

    private static final String DSD_URN = "urn:sdmx:org.sdmx.infomodel.datastructure.DataStructure=TEST:DSD(01.000)";

    @Mock
    private StatisticalOperationsRestInternalFacade statisticalOperationsRestInternalFacade;

    @Mock
    private NoticesRestInternalFacade               noticesRestInternalFacade;

    @Mock
    private DsdProcStatusTransitionExecutor         dsdProcStatusTransitionExecutor;

    @InjectMocks
    private UpdateDsdProcStatusActionHandlder handler;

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
    public void testPublishInternallyWithoutAnyFailureReturnsPlainResultWithNoNotificationException() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        stubExecute(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertSame(updatedDsd, result.getDataStructureDefinitionMetamacDto());
        assertNull(result.getNotificationException());
        Mockito.verifyZeroInteractions(noticesRestInternalFacade);
    }

    @Test
    public void testPublishInternallyWithNotificationFailureAndNoKafkaFailureReportsOnlyTheNotificationFailure() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        stubExecute(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd));
        MetamacWebException notificationFailure = buildWebException("exception.srm.notices.unreachable");
        Mockito.doThrow(notificationFailure).when(dsdProcStatusTransitionExecutor).createPublicationNotification(Mockito.any(ServiceContext.class),
                Mockito.eq(Collections.singletonList(updatedDsd)), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertSame(notificationFailure, result.getNotificationException());
        Mockito.verifyZeroInteractions(noticesRestInternalFacade);
    }

    @Test
    public void testPublishInternallyWithKafkaFailureAndSuccessfulNotificationsKeepsOnlyTheKafkaFailure() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        MetamacWebException kafkaFailure = buildWebException("exception.srm.life_cycle.stream_message_error");
        stubExecute(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd, kafkaFailure));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED));

        assertSame(kafkaFailure, result.getNotificationException());
        assertEquals(1, result.getNotificationException().getWebExceptionItems().size());
        Mockito.verify(noticesRestInternalFacade).createStreamMessageErrorNotification(Mockito.any(ServiceContext.class), Mockito.eq(updatedDsd), Mockito.eq(TypeExternalArtefactsEnum.DATASTRUCTURE));
    }

    @Test
    public void testPublishInternallyWithKafkaFailureAndStreamMessageErrorNotificationFailureMergesBothItems() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        MetamacWebException kafkaFailure = buildWebException("exception.srm.life_cycle.stream_message_error");
        stubExecute(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd, kafkaFailure));
        Mockito.doThrow(buildWebException("exception.srm.notices.unreachable")).when(noticesRestInternalFacade).createStreamMessageErrorNotification(Mockito.any(ServiceContext.class),
                Mockito.eq(updatedDsd), Mockito.eq(TypeExternalArtefactsEnum.DATASTRUCTURE));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED));

        List<String> codes = new ArrayList<String>();
        for (int i = 0; i < result.getNotificationException().getWebExceptionItems().size(); i++) {
            codes.add(result.getNotificationException().getWebExceptionItems().get(i).getCode());
        }
        assertEquals(2, codes.size());
        assertTrue(codes.contains("exception.srm.life_cycle.stream_message_error"));
        assertTrue(codes.contains("exception.srm.notices.unreachable"));
    }

    @Test
    public void testPublishInternallyWithKafkaFailureAndPublicationNotificationFailureStillAttemptsTheStreamMessageNotification() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        MetamacWebException kafkaFailure = buildWebException("exception.srm.life_cycle.stream_message_error");
        stubExecute(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd, kafkaFailure));
        Mockito.doThrow(buildWebException("exception.srm.notices.unreachable")).when(dsdProcStatusTransitionExecutor).createPublicationNotification(Mockito.any(ServiceContext.class),
                Mockito.eq(Collections.singletonList(updatedDsd)), Mockito.eq(ProcStatusEnum.INTERNALLY_PUBLISHED));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.INTERNALLY_PUBLISHED));

        List<String> codes = new ArrayList<String>();
        for (int i = 0; i < result.getNotificationException().getWebExceptionItems().size(); i++) {
            codes.add(result.getNotificationException().getWebExceptionItems().get(i).getCode());
        }
        assertEquals(2, codes.size());
        assertTrue(codes.contains("exception.srm.life_cycle.stream_message_error"));
        assertTrue(codes.contains("exception.srm.notices.unreachable"));
        // The Kafka failure having already made notificationException non-null must not skip the stream message notice
        Mockito.verify(noticesRestInternalFacade).createStreamMessageErrorNotification(Mockito.any(ServiceContext.class), Mockito.eq(updatedDsd), Mockito.eq(TypeExternalArtefactsEnum.DATASTRUCTURE));
    }

    @Test
    public void testNonPublicationTransitionNeverNotifiesEvenIfTheExecutorReturnsNoStreamMessageException() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd();
        DataStructureDefinitionMetamacDto updatedDsd = buildDsd();
        stubExecute(dsd, ProcStatusEnum.PRODUCTION_VALIDATION, new ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto>(updatedDsd));

        UpdateDsdProcStatusResult result = handler.executeSecurityAction(action(dsd, ProcStatusEnum.PRODUCTION_VALIDATION));

        assertNull(result.getNotificationException());
        Mockito.verifyZeroInteractions(noticesRestInternalFacade);
        Mockito.verify(dsdProcStatusTransitionExecutor, Mockito.never()).createPublicationNotification(Mockito.any(ServiceContext.class), Mockito.anyListOf(DataStructureDefinitionMetamacDto.class),
                Mockito.any(ProcStatusEnum.class));
    }

    // ------------------------------------------------------------------------------------------------------------
    // FIXTURES
    // ------------------------------------------------------------------------------------------------------------

    private UpdateDsdProcStatusAction action(DataStructureDefinitionMetamacDto dsd, ProcStatusEnum nextProcStatus) {
        return new UpdateDsdProcStatusAction(dsd, nextProcStatus, null);
    }

    private void stubExecute(DataStructureDefinitionMetamacDto dsd, ProcStatusEnum nextProcStatus, ResourceProcStatusTransitionResult<DataStructureDefinitionMetamacDto> transitionResult)
            throws MetamacException, MetamacWebException {
        Mockito.when(dsdProcStatusTransitionExecutor.execute(Mockito.any(ServiceContext.class), Mockito.eq(dsd), Mockito.eq(nextProcStatus), Mockito.eq((Boolean) null), Mockito.anyMap()))
                .thenReturn(transitionResult);
    }

    private DataStructureDefinitionMetamacDto buildDsd() {
        DataStructureDefinitionMetamacDto dsd = new DataStructureDefinitionMetamacDto();
        dsd.setUrn(DSD_URN);
        return dsd;
    }

    private MetamacWebException buildWebException(String code) {
        return new MetamacWebException(code, code);
    }
}
