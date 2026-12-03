package org.siemac.metamac.srm.core.code.serviceimpl;

import static org.junit.Assert.assertEquals;
import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyListOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.fornax.cartridges.sculptor.framework.accessapi.ConditionalCriteria;
import org.fornax.cartridges.sculptor.framework.domain.PagedResult;
import org.fornax.cartridges.sculptor.framework.domain.PagingParameter;
import org.junit.Before;
import org.junit.Test;
import org.siemac.metamac.srm.core.base.domain.SrmLifeCycleMetadata;
import org.siemac.metamac.srm.core.code.domain.CodelistVersionMetamac;
import org.siemac.metamac.srm.core.code.domain.CodelistVersionMetamacRepository;
import org.siemac.metamac.srm.core.code.enume.domain.AccessTypeEnum;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * The startup retry of PENDING/FAILED messages sends them directly, so getPendingOrFailedMessages must apply the sending rule.
 */
public class CodelistStreamMessagingCallbackImplTest {

    private CodelistStreamMessagingCallbackImpl callback;
    private CodelistVersionMetamacRepository    codelistVersionMetamacRepository;

    @Before
    public void setUp() {
        callback = new CodelistStreamMessagingCallbackImpl();
        codelistVersionMetamacRepository = mock(CodelistVersionMetamacRepository.class);
        ReflectionTestUtils.setField(callback, "codelistVersionMetamacRepository", codelistVersionMetamacRepository);
    }

    private CodelistVersionMetamac newCodelistVersion(AccessTypeEnum accessType, ProcStatusEnum procStatus) {
        CodelistVersionMetamac codelistVersion = new CodelistVersionMetamac();
        codelistVersion.setAccessType(accessType);
        codelistVersion.setLifeCycleMetadata(new SrmLifeCycleMetadata(procStatus));
        return codelistVersion;
    }

    @Test
    public void testGetPendingOrFailedMessages_appliesSendingRule() throws Exception {
        CodelistVersionMetamac publicExternally = newCodelistVersion(AccessTypeEnum.PUBLIC, ProcStatusEnum.EXTERNALLY_PUBLISHED);
        CodelistVersionMetamac restrictedInternally = newCodelistVersion(AccessTypeEnum.RESTRICTED, ProcStatusEnum.INTERNALLY_PUBLISHED);
        CodelistVersionMetamac restrictedExternally = newCodelistVersion(AccessTypeEnum.RESTRICTED, ProcStatusEnum.EXTERNALLY_PUBLISHED);
        CodelistVersionMetamac withoutAccessType = newCodelistVersion(null, ProcStatusEnum.INTERNALLY_PUBLISHED);
        List<CodelistVersionMetamac> found = Arrays.asList(publicExternally, restrictedInternally, restrictedExternally, withoutAccessType);
        when(codelistVersionMetamacRepository.findByCondition(anyListOf(ConditionalCriteria.class), any(PagingParameter.class)))
                .thenReturn(new PagedResult<CodelistVersionMetamac>(found, 0, found.size(), found.size()));

        List<CodelistVersionMetamac> result = callback.getPendingOrFailedMessages();

        assertEquals(Arrays.asList(publicExternally, restrictedInternally), result);
    }
}
