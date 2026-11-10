package org.siemac.metamac.srm.web.server.rest;

import java.util.List;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.srm.core.code.dto.VariableElementDto;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

public interface NoticesRestInternalFacade {

    public static final String BEAN_ID = "noticesRestInternalFacade";

    void createInternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createExternalPublicationNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createStreamMessageErrorNotification(ServiceContext serviceContext, MaintainableArtefactDto maintainableArtefactDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;
    void createStreamMessageErrorNotification(ServiceContext serviceContext, List<VariableElementDto> variableElementsDto, TypeExternalArtefactsEnum resourceType) throws MetamacWebException;

    /**
     * Publication notices of a DSD, targeted at the profiles of the functional specification and at the statistical operation of each resource.
     * <p>
     * Only DSD is targeted: the other four resources keep sending their notices to everyone with access to the application, which is a defect of its own reported separately. They are deliberately
     * left on the untargeted path below until it is decided.
     * </p>
     * <p>
     * A batch can mix DSDs of several statistical operations, so these methods split them and emit one notice per operation: a user of one operation must not be told about the resources of
     * another. DSDs without a statistical operation travel in a notice of their own, targeted by profile alone.
     * </p>
     */
    void createInternalPublicationNotificationForDsds(ServiceContext serviceContext, List<DataStructureDefinitionMetamacDto> dsds) throws MetamacWebException;
    void createExternalPublicationNotificationForDsds(ServiceContext serviceContext, List<DataStructureDefinitionMetamacDto> dsds) throws MetamacWebException;

    // Grouped variant: one single notice carrying every resource, instead of one notice per resource. Not targeted by statistical operation nor by profile.

    void createStreamMessageErrorNotificationForResources(ServiceContext serviceContext, List<MaintainableArtefactDto> maintainableArtefactDtos, TypeExternalArtefactsEnum resourceType)
            throws MetamacWebException;
}
