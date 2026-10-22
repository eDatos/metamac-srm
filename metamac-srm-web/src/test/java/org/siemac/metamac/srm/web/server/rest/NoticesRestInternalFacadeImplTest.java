package org.siemac.metamac.srm.web.server.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.ws.rs.core.Response;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.runners.MockitoJUnitRunner;
import org.siemac.metamac.core.common.dto.ExternalItemDto;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.lang.shared.LocaleConstants;
import org.siemac.metamac.notices.rest.internal.v1_0.service.NoticesV1_0;
import org.siemac.metamac.rest.notices.v1_0.domain.Notice;
import org.siemac.metamac.rest.notices.v1_0.domain.Role;
import org.siemac.metamac.rest.notices.v1_0.domain.StatisticalOperation;
import org.siemac.metamac.rest.notices.v1_0.domain.enume.MetamacRolesEnum;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.invocation.MetamacApisLocator;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.category.CategoriesDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.code.CodesDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.concept.ConceptsDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.dsd.DataStructuresDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.organisation.OrganisationsDo2RestMapperV10;
import org.siemac.metamac.web.common.server.rest.utils.RestExceptionUtils;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.siemac.metamac.web.common.shared.exception.MetamacWebExceptionItem;

import com.arte.statistic.sdmx.v2_1.domain.dto.common.RelatedResourceDto;
import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

/**
 * Pure Mockito unit tests, no Spring context. Focused on D15: who a DSD publication notice reaches (profile + statistical operation), and that the four other resources are deliberately left
 * untargeted. {@link MetamacApisLocator#getNoticesRestInternalFacadeV10()} and {@link RestExceptionUtils} are mocked, so no real HTTP call to the notices API is ever made.
 */
@RunWith(MockitoJUnitRunner.class)
public class NoticesRestInternalFacadeImplTest {

    // Pinned on purpose: this is the functional-spec list (7 profiles) plus ADMINISTRADOR, the same list NoticesRestInternalFacadeImpl applies to both internal and external DSD publication.
    private static final MetamacRolesEnum[] DSD_PUBLICATION_ROLES = {MetamacRolesEnum.ADMINISTRADOR, MetamacRolesEnum.JEFE_NORMALIZACION, MetamacRolesEnum.TECNICO_NORMALIZACION,
            MetamacRolesEnum.TECNICO_APOYO_NORMALIZACION, MetamacRolesEnum.JEFE_PRODUCCION, MetamacRolesEnum.TECNICO_PRODUCCION, MetamacRolesEnum.TECNICO_APOYO_PRODUCCION, MetamacRolesEnum.LECTOR};

    private static final String OPERATION_A_URN = "urn:sdmx:org.sdmx.infomodel.base.Agency=TEST:OPERATIONS(1.0).OPERATION_A";
    private static final String OPERATION_B_URN = "urn:sdmx:org.sdmx.infomodel.base.Agency=TEST:OPERATIONS(1.0).OPERATION_B";

    @Mock
    private MetamacApisLocator             metamacApisLocator;

    @Mock
    private RestExceptionUtils             restExceptionUtils;

    @Mock
    private ConceptsDo2RestMapperV10       conceptsDo2RestMapperV10;

    @Mock
    private CodesDo2RestMapperV10          codesDo2RestMapperV10;

    @Mock
    private DataStructuresDo2RestMapperV10 dataStructuresDo2RestMapperV10;

    @Mock
    private OrganisationsDo2RestMapperV10  organisationsDo2RestMapperV10;

    @Mock
    private CategoriesDo2RestMapperV10     categoriesDo2RestMapperV10;

    @Mock
    private NoticesV1_0                    noticesV10;

    @InjectMocks
    private NoticesRestInternalFacadeImpl facade;

    private ServiceContext serviceContext;

    @Before
    public void setUp() throws Exception {
        serviceContext = new ServiceContext("TEST_USER", "TEST_SESSION", "SRM_WEB");
        serviceContext.setProperty(LocaleConstants.locale, new Locale("es"));
        Mockito.when(metamacApisLocator.getNoticesRestInternalFacadeV10()).thenReturn(noticesV10);
    }

    @Test
    public void testCreateInternalPublicationNotificationForDsdsGroupsByStatisticalOperation() throws Exception {
        DataStructureDefinitionMetamacDto dsdOperationA = buildDsd("DSD_A", OPERATION_A_URN);
        DataStructureDefinitionMetamacDto dsdOperationB = buildDsd("DSD_B", OPERATION_B_URN);

        facade.createInternalPublicationNotificationForDsds(serviceContext, Arrays.asList(dsdOperationA, dsdOperationB));

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10, Mockito.times(2)).createNotice(noticeCaptor.capture());
        List<Notice> notices = noticeCaptor.getAllValues();

        assertRoles(notices.get(0));
        assertEquals(OPERATION_A_URN, soleOperationUrn(notices.get(0)));
        assertRoles(notices.get(1));
        assertEquals(OPERATION_B_URN, soleOperationUrn(notices.get(1)));
    }

    @Test
    public void testCreateInternalPublicationNotificationForDsdsWithoutStatisticalOperationGetsOwnGroupTargetedByProfileAlone() throws Exception {
        DataStructureDefinitionMetamacDto dsdWithoutOperation = buildDsd("DSD_NO_OP", null);

        facade.createInternalPublicationNotificationForDsds(serviceContext, Collections.singletonList(dsdWithoutOperation));

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10).createNotice(noticeCaptor.capture());
        assertRoles(noticeCaptor.getValue());
        assertNull(noticeCaptor.getValue().getStatisticalOperations());
    }

    @Test
    public void testCreateExternalPublicationNotificationForDsdsTargetsTheSameRolesAsInternal() throws Exception {
        DataStructureDefinitionMetamacDto dsd = buildDsd("DSD_A", OPERATION_A_URN);

        facade.createExternalPublicationNotificationForDsds(serviceContext, Collections.singletonList(dsd));

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10).createNotice(noticeCaptor.capture());
        assertRoles(noticeCaptor.getValue());
        assertEquals(OPERATION_A_URN, soleOperationUrn(noticeCaptor.getValue()));
    }

    @Test
    public void testCreateInternalPublicationNotificationForDsdsDoesNotStopAtTheFirstFailingGroup() throws Exception {
        DataStructureDefinitionMetamacDto dsdOperationA = buildDsd("DSD_A", OPERATION_A_URN);
        DataStructureDefinitionMetamacDto dsdOperationB = buildDsd("DSD_B", OPERATION_B_URN);
        MetamacWebExceptionItem failureItem = new MetamacWebExceptionItem("exception.srm.notices.unreachable", "unreachable", new Serializable[0]);
        Mockito.doThrow(new MetamacWebException(Collections.singletonList(failureItem))).doNothing().when(restExceptionUtils)
                .checkSendNotificationRestResponseAndThrowErrorIfApplicable(Mockito.any(ServiceContext.class), Mockito.any(Response.class));

        try {
            facade.createInternalPublicationNotificationForDsds(serviceContext, Arrays.asList(dsdOperationA, dsdOperationB));
            fail("One operation failing to notify must not swallow the notice of the others, but the failure must still be reported");
        } catch (MetamacWebException e) {
            assertEquals(1, e.getWebExceptionItems().size());
            assertEquals("exception.srm.notices.unreachable", e.getWebExceptionItems().get(0).getCode());
        }
        Mockito.verify(noticesV10, Mockito.times(2)).createNotice(Mockito.any(Notice.class));
    }

    @Test
    public void testCreateInternalPublicationNotificationForNonDsdResourceIsNotTargeted() throws Exception {
        MaintainableArtefactDto codelist = buildMaintainableArtefact("CL_TEST");

        facade.createInternalPublicationNotification(serviceContext, codelist, TypeExternalArtefactsEnum.CODELIST);

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10).createNotice(noticeCaptor.capture());
        assertNull("The 4 non-DSD resources must keep reaching everyone with access to the application; narrowing them is a separate, undecided functional change", noticeCaptor.getValue().getRoles());
        assertNull(noticeCaptor.getValue().getStatisticalOperations());
    }

    @Test
    public void testCreateExternalPublicationNotificationForNonDsdResourceIsNotTargeted() throws Exception {
        MaintainableArtefactDto codelist = buildMaintainableArtefact("CL_TEST");

        facade.createExternalPublicationNotification(serviceContext, codelist, TypeExternalArtefactsEnum.CODELIST);

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10).createNotice(noticeCaptor.capture());
        assertNull(noticeCaptor.getValue().getRoles());
        assertNull(noticeCaptor.getValue().getStatisticalOperations());
    }

    @Test
    public void testCreateStreamMessageErrorNotificationForResourcesSendsOneUntargetedNoticeForTheWholeBatch() throws Exception {
        MaintainableArtefactDto resourceA = buildMaintainableArtefact("CL_A");
        MaintainableArtefactDto resourceB = buildMaintainableArtefact("CL_B");

        facade.createStreamMessageErrorNotificationForResources(serviceContext, Arrays.asList(resourceA, resourceB), TypeExternalArtefactsEnum.CODELIST);

        ArgumentCaptor<Notice> noticeCaptor = ArgumentCaptor.forClass(Notice.class);
        Mockito.verify(noticesV10).createNotice(noticeCaptor.capture());
        assertNull(noticeCaptor.getValue().getRoles());
        assertNull(noticeCaptor.getValue().getStatisticalOperations());
    }

    // ------------------------------------------------------------------------------------------------------------
    // FIXTURES
    // ------------------------------------------------------------------------------------------------------------

    private void assertRoles(Notice notice) {
        List<Role> actualRoles = notice.getRoles().getRoles();
        assertEquals(DSD_PUBLICATION_ROLES.length, actualRoles.size());
        for (int i = 0; i < DSD_PUBLICATION_ROLES.length; i++) {
            assertEquals(DSD_PUBLICATION_ROLES[i].toString(), actualRoles.get(i).getName());
        }
    }

    private String soleOperationUrn(Notice notice) {
        List<StatisticalOperation> operations = notice.getStatisticalOperations().getStatisticalOperations();
        assertEquals(1, operations.size());
        return operations.get(0).getUrn();
    }

    private DataStructureDefinitionMetamacDto buildDsd(String code, String statisticalOperationUrn) {
        DataStructureDefinitionMetamacDto dsd = new DataStructureDefinitionMetamacDto();
        dsd.setCode(code);
        dsd.setUrn("urn:sdmx:org.sdmx.infomodel.datastructure.DataStructure=TEST:" + code + "(01.000)");
        dsd.setVersionLogic("01.000");
        dsd.setMaintainer(buildMaintainer());
        if (statisticalOperationUrn != null) {
            ExternalItemDto statisticalOperation = new ExternalItemDto();
            statisticalOperation.setUrn(statisticalOperationUrn);
            dsd.setStatisticalOperation(statisticalOperation);
        }
        return dsd;
    }

    private MaintainableArtefactDto buildMaintainableArtefact(String code) {
        MaintainableArtefactDto resource = new MaintainableArtefactDto();
        resource.setCode(code);
        resource.setUrn("urn:sdmx:org.sdmx.infomodel.codelist.Codelist=TEST:" + code + "(01.000)");
        resource.setVersionLogic("01.000");
        resource.setMaintainer(buildMaintainer());
        return resource;
    }

    private RelatedResourceDto buildMaintainer() {
        RelatedResourceDto maintainer = new RelatedResourceDto();
        maintainer.setCode("TEST");
        return maintainer;
    }
}
