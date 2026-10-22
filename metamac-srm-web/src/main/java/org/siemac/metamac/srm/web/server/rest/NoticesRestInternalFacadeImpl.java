package org.siemac.metamac.srm.web.server.rest;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.ws.rs.core.Response;

import org.apache.commons.lang.StringUtils;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.dto.InternationalStringDto;
import org.siemac.metamac.core.common.dto.LocalisedStringDto;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.lang.LocaleUtil;
import org.siemac.metamac.core.common.util.ServiceContextUtils;
import org.siemac.metamac.rest.common.v1_0.domain.InternationalString;
import org.siemac.metamac.rest.common.v1_0.domain.LocalisedString;
import org.siemac.metamac.rest.common.v1_0.domain.ResourceLink;
import org.siemac.metamac.rest.notices.v1_0.domain.Message;
import org.siemac.metamac.rest.notices.v1_0.domain.ResourceInternal;
import org.siemac.metamac.rest.notices.v1_0.domain.enume.MetamacApplicationsEnum;
import org.siemac.metamac.rest.notices.v1_0.domain.enume.MetamacRolesEnum;
import org.siemac.metamac.rest.notices.v1_0.domain.utils.MessageBuilder;
import org.siemac.metamac.rest.notices.v1_0.domain.utils.NoticeBuilder;
import org.siemac.metamac.srm.core.code.dto.VariableElementDto;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.invocation.MetamacApisLocator;
import org.siemac.metamac.srm.core.notices.ServiceNoticeAction;
import org.siemac.metamac.srm.core.notices.ServiceNoticeMessage;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.category.CategoriesDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.code.CodesDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.concept.ConceptsDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.dsd.DataStructuresDo2RestMapperV10;
import org.siemac.metamac.srm.rest.internal.v1_0.mapper.organisation.OrganisationsDo2RestMapperV10;
import org.siemac.metamac.srm.web.server.utils.ExternalItemUtils;
import org.siemac.metamac.web.common.server.rest.utils.RestExceptionUtils;
import org.siemac.metamac.web.common.server.utils.WebExceptionUtils;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.siemac.metamac.web.common.shared.exception.MetamacWebExceptionItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;
import com.arte.statistic.sdmx.v2_1.domain.enume.organisation.domain.OrganisationSchemeTypeEnum;

@Component(NoticesRestInternalFacade.BEAN_ID)
public class NoticesRestInternalFacadeImpl implements NoticesRestInternalFacade {

    @Autowired
    private MetamacApisLocator             metamacApisLocator;

    @Autowired
    private RestExceptionUtils             restExceptionUtils;

    @Autowired
    private ConceptsDo2RestMapperV10       conceptsDo2RestMapperV10;

    @Autowired
    private CodesDo2RestMapperV10          codesDo2RestMapperV10;

    @Autowired
    private DataStructuresDo2RestMapperV10 dataStructuresDo2RestMapperV10;

    @Autowired
    private OrganisationsDo2RestMapperV10  organisationsDo2RestMapperV10;

    @Autowired
    private CategoriesDo2RestMapperV10     categoriesDo2RestMapperV10;

    /**
     * Profiles that receive the publication notices of a DSD, per the functional specification.
     * <p>
     * The same set applies to the internal and the external publication: the specification does not tell them apart and, until this was written, the two lists had drifted — the external one was
     * missing a profile. One single constant so they cannot drift again.
     * </p>
     * <p>
     * ADMINISTRADOR is not in the specification and is added on top of it, because that profile has to receive everything. Note that the notices API combines profile and statistical operation with
     * AND, so an ADMINISTRADOR with statistical operations assigned only gets the notices of those; the ones with none assigned get everything, which is the usual case.
     * </p>
     */
    private static final MetamacRolesEnum[] DSD_PUBLICATION_ROLES = {MetamacRolesEnum.ADMINISTRADOR, MetamacRolesEnum.JEFE_NORMALIZACION, MetamacRolesEnum.TECNICO_NORMALIZACION,
            MetamacRolesEnum.TECNICO_APOYO_NORMALIZACION, MetamacRolesEnum.JEFE_PRODUCCION, MetamacRolesEnum.TECNICO_PRODUCCION, MetamacRolesEnum.TECNICO_APOYO_PRODUCCION, MetamacRolesEnum.LECTOR};

    /**
     * Publication notice of one of the four resources that are not a DSD.
     * <p>
     * Deliberately sent with no profile and no statistical operation, which reaches everyone with access to the application. That is what these four have always done — the profiles were being
     * dropped on the way to the notices API — and it is left untouched on purpose: narrowing the audience of a notice is a functional decision, and the one taken so far only covers the DSD.
     * </p>
     */
    @Override
    public void createInternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException {
        createNotification(serviceContext, ServiceNoticeAction.RESOURCE_INTERNAL_PUBLICATION, ServiceNoticeMessage.RESOURCE_INTERNAL_PUBLICATION_OK,
                Collections.singletonList(maintainableArtefactDto), resourceType, null, null);
    }

    /**
     * @see #createInternalPublicationNotification(ServiceContext, MaintainableArtefactDto, TypeExternalArtefactsEnum)
     */
    @Override
    public void createExternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException {
        createNotification(serviceContext, ServiceNoticeAction.RESOURCE_EXTERNAL_PUBLICATION, ServiceNoticeMessage.RESOURCE_EXTERNAL_PUBLICATION_OK,
                Collections.singletonList(maintainableArtefactDto), resourceType, null, null);
    }

    @Override
    public void createStreamMessageErrorNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException {
        createStreamMessageErrorNotificationForResources(serviceContext, Collections.singletonList(maintainableArtefactDto), resourceType);
    }

    @Override
    public void createInternalPublicationNotificationForDsds(ServiceContext serviceContext, List<DataStructureDefinitionMetamacDto> dsds) throws MetamacWebException {
        createDsdPublicationNotifications(serviceContext, ServiceNoticeAction.RESOURCE_INTERNAL_PUBLICATION, ServiceNoticeMessage.RESOURCE_INTERNAL_PUBLICATION_OK, dsds);
    }

    @Override
    public void createExternalPublicationNotificationForDsds(ServiceContext serviceContext, List<DataStructureDefinitionMetamacDto> dsds) throws MetamacWebException {
        createDsdPublicationNotifications(serviceContext, ServiceNoticeAction.RESOURCE_EXTERNAL_PUBLICATION, ServiceNoticeMessage.RESOURCE_EXTERNAL_PUBLICATION_OK, dsds);
    }

    @Override
    public void createStreamMessageErrorNotificationForResources(ServiceContext serviceContext, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException {
        createNotification(serviceContext, ServiceNoticeAction.STREAM_MESSAGE_SEND, ServiceNoticeMessage.STREAM_MESSAGE_SEND_ERROR, maintainableArtefactDtos, resourceType, null, null);
    }

    /**
     * Emits one notice per statistical operation present in the batch, never stopping at the first failure: an operation whose notice could not be sent must not take the notices of the others down
     * with it. Everything that failed is reported together at the end.
     */
    private void createDsdPublicationNotifications(ServiceContext serviceContext, String actionCode, String messageCode, List<DataStructureDefinitionMetamacDto> dsds) throws MetamacWebException {

        List<MetamacWebExceptionItem> failures = new ArrayList<MetamacWebExceptionItem>();
        Map<String, List<MaintainableArtefactDto>> dsdsByStatisticalOperationUrn = groupByStatisticalOperationUrn(dsds);

        for (Map.Entry<String, List<MaintainableArtefactDto>> entry : dsdsByStatisticalOperationUrn.entrySet()) {
            try {
                createNotification(serviceContext, actionCode, messageCode, entry.getValue(), TypeExternalArtefactsEnum.DATASTRUCTURE, DSD_PUBLICATION_ROLES, entry.getKey());
            } catch (MetamacWebException e) {
                failures.addAll(e.getWebExceptionItems());
            }
        }

        if (!failures.isEmpty()) {
            throw new MetamacWebException(failures);
        }
    }

    /**
     * Splits the DSDs by the urn of their statistical operation, keeping the ones that have none under a {@code null} key so that they still get a notice, targeted by profile alone.
     */
    private Map<String, List<MaintainableArtefactDto>> groupByStatisticalOperationUrn(List<DataStructureDefinitionMetamacDto> dsds) {
        Map<String, List<MaintainableArtefactDto>> dsdsByStatisticalOperationUrn = new LinkedHashMap<String, List<MaintainableArtefactDto>>();
        for (DataStructureDefinitionMetamacDto dsd : dsds) {
            String statisticalOperationUrn = dsd.getStatisticalOperation() == null ? null : dsd.getStatisticalOperation().getUrn();
            if (!dsdsByStatisticalOperationUrn.containsKey(statisticalOperationUrn)) {
                dsdsByStatisticalOperationUrn.put(statisticalOperationUrn, new ArrayList<MaintainableArtefactDto>());
            }
            dsdsByStatisticalOperationUrn.get(statisticalOperationUrn).add(dsd);
        }
        return dsdsByStatisticalOperationUrn;
    }

    @Override
    public void createStreamMessageErrorNotification(ServiceContext serviceContext, List<VariableElementDto> variableElementsDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException {
        List<ResourceInternal> resources = new ArrayList<ResourceInternal>();
        for (VariableElementDto variableElementDto : variableElementsDto) {
            resources.add(variableElementToResourceInternal(variableElementDto));
        }

        createNotification(serviceContext, ServiceNoticeAction.STREAM_MESSAGE_SEND, ServiceNoticeMessage.STREAM_MESSAGE_SEND_ERROR, resources.toArray(new ResourceInternal[resources.size()]),
                resourceType, null, null);
    }

    /**
     * @param roles profiles the notice is restricted to, or <code>null</code> to leave it unrestricted, which reaches everyone with access to the application
     * @param statisticalOperationUrn statistical operation the notice is restricted to, or <code>null</code> to leave it unrestricted. Note that the notices API joins this with the profiles using
     *            AND, and that it lets through the users with no statistical operation assigned
     */
    private void createNotification(ServiceContext ctx, String actionCode, String messageCode, ResourceInternal[] resources, TypeExternalArtefactsEnum resourceType, MetamacRolesEnum[] roles,
            String statisticalOperationUrn) throws MetamacWebException {

        MetamacApplicationsEnum[] applications = {MetamacApplicationsEnum.GESTOR_RECURSOS_ESTRUCTURALES};

        String sendingApp = MetamacApplicationsEnum.GESTOR_RECURSOS_ESTRUCTURALES.getName();
        String subject = buildSubject(ctx, actionCode, resourceType);
        String messageText = buildMessage(ctx, messageCode, resourceType);

        Message message = MessageBuilder.message().withText(messageText).withResources(resources).build();

        NoticeBuilder notification = NoticeBuilder.notification().withMessages(message).withSendingApplication(sendingApp).withSendingUser(ctx.getUserId()).withSubject(subject)
                .withApplications(applications);
        if (roles != null) {
            notification.withRoles(roles);
        }
        if (StringUtils.isNotBlank(statisticalOperationUrn)) {
            notification.withStatisticalOperations(statisticalOperationUrn);
        }

        try {
            Response response = metamacApisLocator.getNoticesRestInternalFacadeV10().createNotice(notification.build());
            restExceptionUtils.checkSendNotificationRestResponseAndThrowErrorIfApplicable(ctx, response);
        } catch (MetamacException e) {
            throw WebExceptionUtils.createMetamacWebException(e);
        }
    }

    private void createNotification(ServiceContext ctx, String actionCode, String messageCode, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType,
            MetamacRolesEnum[] roles, String statisticalOperationUrn) throws MetamacWebException {

        List<ResourceInternal> resources = new ArrayList<ResourceInternal>();
        for (MaintainableArtefactDto maintainableArtefactDto : maintainableArtefactDtos) {
            resources.add(this.maintainableResourceToResourceInternal(ctx, maintainableArtefactDto, resourceType));
        }

        createNotification(ctx, actionCode, messageCode, resources.toArray(new ResourceInternal[resources.size()]), resourceType, roles, statisticalOperationUrn);
    }

    private ResourceInternal maintainableResourceToResourceInternal(ServiceContext ctx, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) {
        ResourceInternal resource = new ResourceInternal();
        if (maintainableArtefactDto != null) {
            resource.setId(maintainableArtefactDto.getCode());
            resource.setUrn(maintainableArtefactDto.getUrn());
            resource.setKind(ExternalItemUtils.getResourceKind(resourceType));
            resource.setName(this.toInternationalString(maintainableArtefactDto.getName()));
            resource.setManagementAppLink(getMaintainableArtefactManagementApplicationLink(maintainableArtefactDto, resourceType));
            resource.setSelfLink(getMaintainableArtefactSelfLink(maintainableArtefactDto, resourceType));
        }
        return resource;
    }

    private ResourceInternal variableElementToResourceInternal(VariableElementDto variableElementDto) {
        ResourceInternal resource = new ResourceInternal();
        if (variableElementDto != null) {
            resource.setId(variableElementDto.getCode());
            resource.setUrn(variableElementDto.getUrn());
            resource.setKind(ExternalItemUtils.getResourceKind(TypeExternalArtefactsEnum.VARIABLE_ELEMENT));
            resource.setName(this.toInternationalString(variableElementDto.getShortName()));
            resource.setManagementAppLink(codesDo2RestMapperV10.toVariableElementManagementApplicationLink(variableElementDto.getVariable().getCode(), variableElementDto.getCode()));
            resource.setSelfLink(codesDo2RestMapperV10.toVariableElementSelfLink(variableElementDto.getVariable().getCode(), variableElementDto.getCode()));
        }
        return resource;
    }

    private ResourceLink getMaintainableArtefactSelfLink(MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) {
        String agencyId = maintainableArtefactDto.getMaintainer().getCode();
        String resourceId = maintainableArtefactDto.getCode();
        String version = maintainableArtefactDto.getVersionLogic();
        switch (resourceType) {
            case CONCEPT_SCHEME:
                return conceptsDo2RestMapperV10.toConceptSchemeSelfLink(agencyId, resourceId, version);
            case CODELIST:
                return codesDo2RestMapperV10.toCodelistSelfLink(agencyId, resourceId, version);
            case DATASTRUCTURE:
                return dataStructuresDo2RestMapperV10.toDataStructureSelfLink(agencyId, resourceId, version);
            case ORGANISATION_UNIT_SCHEME:
                return getOrganisationSchemeSelfLink(agencyId, resourceId, version, OrganisationSchemeTypeEnum.ORGANISATION_UNIT_SCHEME);
            case DATA_CONSUMER_SCHEME:
                return getOrganisationSchemeSelfLink(agencyId, resourceId, version, OrganisationSchemeTypeEnum.DATA_CONSUMER_SCHEME);
            case DATA_PROVIDER_SCHEME:
                return getOrganisationSchemeSelfLink(agencyId, resourceId, version, OrganisationSchemeTypeEnum.DATA_PROVIDER_SCHEME);
            case AGENCY_SCHEME:
                return getOrganisationSchemeSelfLink(agencyId, resourceId, version, OrganisationSchemeTypeEnum.AGENCY_SCHEME);
            case CATEGORY_SCHEME:
                return categoriesDo2RestMapperV10.toCategorySchemeSelfLink(agencyId, resourceId, version);
            default:
                return null;
        }
    }

    private ResourceLink getOrganisationSchemeSelfLink(String agencyId, String resourceId, String version, OrganisationSchemeTypeEnum organisationSchemeType) {
        return organisationsDo2RestMapperV10.toOrganisationSchemeSelfLink(agencyId, resourceId, version, organisationSchemeType);
    }

    private String getMaintainableArtefactManagementApplicationLink(MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) {
        String urn = maintainableArtefactDto.getUrn();
        switch (resourceType) {
            case CONCEPT_SCHEME:
                return conceptsDo2RestMapperV10.toConceptSchemeManagementApplicationLink(urn);
            case CODELIST:
                return codesDo2RestMapperV10.toCodelistManagementApplicationLink(urn);
            case DATASTRUCTURE:
                return dataStructuresDo2RestMapperV10.toDataStructureManagementApplicationLink(urn);
            case ORGANISATION_UNIT_SCHEME:
                return getOrganisationSchemeManagementApplicationLink(urn, OrganisationSchemeTypeEnum.ORGANISATION_UNIT_SCHEME);
            case DATA_CONSUMER_SCHEME:
                return getOrganisationSchemeManagementApplicationLink(urn, OrganisationSchemeTypeEnum.DATA_CONSUMER_SCHEME);
            case DATA_PROVIDER_SCHEME:
                return getOrganisationSchemeManagementApplicationLink(urn, OrganisationSchemeTypeEnum.DATA_PROVIDER_SCHEME);
            case AGENCY_SCHEME:
                return getOrganisationSchemeManagementApplicationLink(urn, OrganisationSchemeTypeEnum.AGENCY_SCHEME);
            case CATEGORY_SCHEME:
                return categoriesDo2RestMapperV10.toCategorySchemeManagementApplicationLink(urn);
            default:
                return null;
        }
    }

    private String getOrganisationSchemeManagementApplicationLink(String urn, OrganisationSchemeTypeEnum organisationSchemeType) {
        return organisationsDo2RestMapperV10.toOrganisationSchemeManagementApplicationLink(urn, organisationSchemeType);
    }

    private InternationalString toInternationalString(InternationalStringDto sources) {
        if (sources == null) {
            return null;
        }
        InternationalString targets = new InternationalString();
        for (LocalisedStringDto source : sources.getTexts()) {
            LocalisedString target = new LocalisedString();
            target.setValue(source.getLabel());
            target.setLang(source.getLocale());
            targets.getTexts().add(target);
        }
        return targets;
    }

    private String buildSubject(ServiceContext ctx, String actionCode, TypeExternalArtefactsEnum resourceType) {
        Locale locale = ServiceContextUtils.getLocale(ctx);
        String localizedMessage = getLocalizedMessage(locale, actionCode);
        String localizedResourceTypeName = getLocalizedResourceTypeName(locale, resourceType);
        localizedMessage = MessageFormat.format(localizedMessage, localizedResourceTypeName);
        return localizedMessage;
    }

    private String buildMessage(ServiceContext ctx, String messageCode, TypeExternalArtefactsEnum resourceType) {
        Locale locale = ServiceContextUtils.getLocale(ctx);
        return getLocalizedMessage(locale, messageCode);
    }

    private String getLocalizedResourceTypeName(Locale locale, TypeExternalArtefactsEnum resourceType) {
        String resourceTypeCode = ExternalItemUtils.getResourceNameParameter(resourceType);
        return getLocalizedMessage(locale, resourceTypeCode);
    }

    private String getLocalizedMessage(Locale locale, String code) {
        return LocaleUtil.getMessageForCode(code, locale);
    }
}
