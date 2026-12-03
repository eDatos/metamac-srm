package org.siemac.metamac.srm.core.code.serviceimpl;

import static org.junit.Assert.assertEquals;
import static org.mockito.Matchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.siemac.metamac.srm.core.base.domain.SrmLifeCycleMetadata;
import org.siemac.metamac.srm.core.code.domain.CodelistVersionMetamac;
import org.siemac.metamac.srm.core.code.enume.domain.AccessTypeEnum;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.enume.domain.StreamMessageStatusEnum;
import org.siemac.metamac.srm.core.serviceapi.StreamMessagingService;
import org.siemac.metamac.srm.core.serviceimpl.result.ResourceVersionPublicationResult;
import org.siemac.metamac.srm.core.serviceimpl.result.SendStreamMessageResult;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Unit tests for the RESTRICTED/PUBLIC Kafka sending rule in {@link CodelistLifeCycleImpl#notifyPublicationInternal}.
 * Exercised through resendMessage (same code path used by resendCodelist), which does not touch the database or Kafka:
 * streamMessagingService is mocked, so no real message is ever sent.
 */
public class CodelistLifeCycleImplTest {

    private CodelistLifeCycleImpl   codelistLifeCycle;
    private StreamMessagingService  streamMessagingService;

    @Before
    public void setUp() {
        codelistLifeCycle = new CodelistLifeCycleImpl();
        streamMessagingService = mock(StreamMessagingService.class);
        ReflectionTestUtils.setField(codelistLifeCycle, "streamMessagingService", streamMessagingService);
    }

    private CodelistVersionMetamac newCodelistVersion(AccessTypeEnum accessType, ProcStatusEnum procStatus) {
        CodelistVersionMetamac codelistVersion = new CodelistVersionMetamac();
        codelistVersion.setAccessType(accessType);
        codelistVersion.setLifeCycleMetadata(new SrmLifeCycleMetadata(procStatus));
        return codelistVersion;
    }

    @Test
    public void testResendMessage_public_isSent() throws Exception {
        CodelistVersionMetamac codelistVersion = newCodelistVersion(AccessTypeEnum.PUBLIC, ProcStatusEnum.EXTERNALLY_PUBLISHED);
        when(streamMessagingService.sendMessage(any(), any())).thenReturn(new SendStreamMessageResult(StreamMessageStatusEnum.SENT, null));

        ResourceVersionPublicationResult<?> result = codelistLifeCycle.resendMessage(null, codelistVersion);

        verify(streamMessagingService, times(1)).sendMessage(any(), any());
        assertEquals(StreamMessageStatusEnum.SENT, result.getContent());
    }

    @Test
    public void testResendMessage_restrictedPublishedInternally_isSent() throws Exception {
        CodelistVersionMetamac codelistVersion = newCodelistVersion(AccessTypeEnum.RESTRICTED, ProcStatusEnum.INTERNALLY_PUBLISHED);
        when(streamMessagingService.sendMessage(any(), any())).thenReturn(new SendStreamMessageResult(StreamMessageStatusEnum.SENT, null));

        ResourceVersionPublicationResult<?> result = codelistLifeCycle.resendMessage(null, codelistVersion);

        verify(streamMessagingService, times(1)).sendMessage(any(), any());
        assertEquals(StreamMessageStatusEnum.SENT, result.getContent());
    }

    @Test
    public void testResendMessage_restrictedPublishedExternally_isNotSent() throws Exception {
        CodelistVersionMetamac codelistVersion = newCodelistVersion(AccessTypeEnum.RESTRICTED, ProcStatusEnum.EXTERNALLY_PUBLISHED);

        ResourceVersionPublicationResult<?> result = codelistLifeCycle.resendMessage(null, codelistVersion);

        verify(streamMessagingService, never()).sendMessage(any(), any());
        verify(streamMessagingService, never()).sendMessageAfterCommit(any(), any());
        assertEquals(StreamMessageStatusEnum.WITHOUT_ACTION, result.getContent());
        assertEquals(StreamMessageStatusEnum.WITHOUT_ACTION, codelistVersion.getStreamMessageStatus());
    }

    @Test
    public void testResendMessage_restrictedDraft_isNotSent() throws Exception {
        CodelistVersionMetamac codelistVersion = newCodelistVersion(AccessTypeEnum.RESTRICTED, ProcStatusEnum.DRAFT);

        ResourceVersionPublicationResult<?> result = codelistLifeCycle.resendMessage(null, codelistVersion);

        verify(streamMessagingService, never()).sendMessage(any(), any());
        assertEquals(StreamMessageStatusEnum.WITHOUT_ACTION, result.getContent());
    }

    @Test
    public void testResendMessage_publicDraft_isNotSent() throws Exception {
        CodelistVersionMetamac codelistVersion = newCodelistVersion(AccessTypeEnum.PUBLIC, ProcStatusEnum.DRAFT);

        ResourceVersionPublicationResult<?> result = codelistLifeCycle.resendMessage(null, codelistVersion);

        verify(streamMessagingService, never()).sendMessage(any(), any());
        assertEquals(StreamMessageStatusEnum.WITHOUT_ACTION, result.getContent());
    }
}
