package org.siemac.metamac.srm.web.server.rest;

import java.util.List;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.srm.core.code.dto.VariableElementDto;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

public interface NoticesRestInternalFacade {

    public static final String BEAN_ID = "noticesRestInternalFacade";

    void createInternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createExternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createStreamMessageErrorNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createStreamMessageErrorNotification(ServiceContext serviceContext, List<VariableElementDto> variableElementsDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;

    // Grouped variants: one single notice carrying every resource, instead of one notice per resource. SRM does not target notices by statistical operation, so there is nothing to group by.

    void createInternalPublicationNotificationForResources(ServiceContext serviceContext, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException;
    void createExternalPublicationNotificationForResources(ServiceContext serviceContext, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException;
    void createStreamMessageErrorNotificationForResources(ServiceContext serviceContext, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException;
}
