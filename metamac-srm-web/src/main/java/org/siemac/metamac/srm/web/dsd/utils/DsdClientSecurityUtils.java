package org.siemac.metamac.srm.web.dsd.utils;

import java.util.Date;

import org.siemac.metamac.core.common.util.shared.BooleanUtils;
import org.siemac.metamac.core.common.util.shared.VersionUtil;
import org.siemac.metamac.srm.core.common.service.utils.shared.ProcStatusForActionsUtils;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacBasicDto;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.security.shared.SharedDsdSecurityUtils;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.client.utils.TasksClientSecurityUtils;

import com.arte.statistic.sdmx.v2_1.domain.dto.category.CategorisationDto;
import com.arte.statistic.sdmx.v2_1.domain.dto.common.RelatedResourceDto;

public class DsdClientSecurityUtils {

    // DSD

    public static boolean canCreateDsd() {
        // The operation is null because we only want to know if the create button can be shown (and we do not know the operation yet!)
        return SharedDsdSecurityUtils.canCreateDataStructureDefinition(MetamacSrmWeb.getCurrentUser(), null);
    }

    public static boolean canUpdateDsd(ProcStatusEnum procStatus, String operationCode) {
        return SharedDsdSecurityUtils.canUpdateDataStructureDefinition(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
    }

    public static boolean canVersioningDsd(String operationCode, RelatedResourceDto maintainer, String versionLogic) {
        if (!org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(maintainer)) {
            return false;
        }
        if (!VersionUtil.isTemporalVersion(versionLogic)) {
            // The scheme can only be version when the temporal version has been previously created
            return false;
        }
        return SharedDsdSecurityUtils.canVersioningDsd(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canCreateDsdTemporalVersion(String operationCode) {
        return SharedDsdSecurityUtils.canCreateDsdTemporalVersion(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canDeleteDsd(ProcStatusEnum procStatus, String operationCode) {
        return SharedDsdSecurityUtils.canDeleteDsd(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
    }

    public static boolean canCancelDsdValidity(DataStructureDefinitionMetamacBasicDto dataStructureDefinitionMetamacBasicDto) {
        return canCancelDsdValidity(dataStructureDefinitionMetamacBasicDto.getUrn(), CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacBasicDto),
                dataStructureDefinitionMetamacBasicDto.getMaintainer(), dataStructureDefinitionMetamacBasicDto.getVersionLogic(), dataStructureDefinitionMetamacBasicDto.getLifeCycle().getProcStatus(),
                dataStructureDefinitionMetamacBasicDto.getValidTo());
    }

    public static boolean canExportDsd(String versionLogic) {
        return TasksClientSecurityUtils.canExportResource(versionLogic);
    }

    public static boolean canCancelDsdValidity(String urn, String operationCode, RelatedResourceDto maintainer, String versionLogic, ProcStatusEnum procStatus, Date validTo) {

        // validity was already ended
        if (validTo != null) {
            return false;
        }

        // only externally published resources can be canceled
        if (!ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(procStatus)) {
            return false;
        }

        return SharedDsdSecurityUtils.canEndDsdValidity(MetamacSrmWeb.getCurrentUser(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(urn, maintainer, versionLogic, true);
    }

    public static boolean canAnnounceDsd(String operationCode) {
        return SharedDsdSecurityUtils.canAnnounceDsd(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canSendDsdToProductionValidation(String operationCode) {
        return SharedDsdSecurityUtils.canSendDsdToProductionValidation(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canSendDsdToDiffusionValidation(String operationCode) {
        return SharedDsdSecurityUtils.canSendDsdToDiffusionValidation(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canRejectDsdValidation(ProcStatusEnum procStatus, String operationCode) {
        return SharedDsdSecurityUtils.canRejectDsdValidation(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
    }

    public static boolean canPublishDsdInternally(String operationCode) {
        return SharedDsdSecurityUtils.canPublishDsdInternally(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canPublishDsdExternally(String operationCode) {
        return SharedDsdSecurityUtils.canPublishDsdExternally(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    public static boolean canResendDsdStreamMessage(String operationCode) {
        return SharedDsdSecurityUtils.canResendDsd(MetamacSrmWeb.getCurrentUser(), operationCode);
    }

    // LIFE CYCLE, PER RECORD
    //
    // The variants above only check the role: the state table used to live inlined in LifeCycleMainFormLayout.updateVisibility(), which cannot be asked about a single record. These variants answer
    // "may this DSD perform this action?" by combining the shared state table with the role, so a listing can ask the very same question the detail page asks.
    //
    // Criterion for a selection of several DSDs: show the button when every selected DSD passes the predicate. That is not the same as requiring them all to be in the same state — sending to
    // production validation is legal from DRAFT and from VALIDATION_REJECTED, and rejecting is legal from both validation states.
    //
    // Temporal versions and non-default maintainers are deliberately NOT checked here: those are exclusions, not impediments. The button stays visible, the action runs over the eligible subset and
    // the excluded ones are reported.

    public static boolean canSendDsdToProductionValidation(DataStructureDefinitionMetamacBasicDto dsd) {
        return ProcStatusForActionsUtils.canSendToProductionValidation(dsd.getLifeCycle().getProcStatus())
                && canSendDsdToProductionValidation(CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
    }

    public static boolean canSendDsdToDiffusionValidation(DataStructureDefinitionMetamacBasicDto dsd) {
        return ProcStatusForActionsUtils.canSendToDiffusionValidation(dsd.getLifeCycle().getProcStatus())
                && canSendDsdToDiffusionValidation(CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
    }

    /**
     * Rejecting is a single action reachable from the two validation states, and the required role depends on which one: rejecting a diffusion validation is more restricted than rejecting a
     * production one, which {@link SharedDsdSecurityUtils#canRejectDsdValidation} already takes into account.
     */
    public static boolean canRejectDsdValidation(DataStructureDefinitionMetamacBasicDto dsd) {
        ProcStatusEnum procStatus = dsd.getLifeCycle().getProcStatus();
        return ProcStatusForActionsUtils.canRejectValidation(procStatus) && canRejectDsdValidation(procStatus, CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
    }

    public static boolean canPublishDsdInternally(DataStructureDefinitionMetamacBasicDto dsd) {
        return ProcStatusForActionsUtils.canPublishInternally(dsd.getLifeCycle().getProcStatus()) && canPublishDsdInternally(CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
    }

    public static boolean canPublishDsdExternally(DataStructureDefinitionMetamacBasicDto dsd) {
        return ProcStatusForActionsUtils.canPublishExternally(dsd.getLifeCycle().getProcStatus()) && canPublishDsdExternally(CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
    }

    /**
     * Whether this DSD may be moved to the given state, so that a caller holding the target state does not have to switch over the five actions itself.
     */
    public static boolean canChangeDsdProcStatusTo(DataStructureDefinitionMetamacBasicDto dsd, ProcStatusEnum nextProcStatus) {
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(nextProcStatus)) {
            return canSendDsdToProductionValidation(dsd);
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(nextProcStatus)) {
            return canSendDsdToDiffusionValidation(dsd);
        } else if (ProcStatusEnum.VALIDATION_REJECTED.equals(nextProcStatus)) {
            return canRejectDsdValidation(dsd);
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return canPublishDsdInternally(dsd);
        } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return canPublishDsdExternally(dsd);
        }
        return false;
    }

    public static boolean canCopyDsd(RelatedResourceDto maintainer) {
        // Only resources from other organisations can be copied
        return SharedDsdSecurityUtils.canCopyDataStructureDefinition(MetamacSrmWeb.getCurrentUser()) && !org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(maintainer);
    }

    public static boolean canCopyDsdKeepingMaintainer(RelatedResourceDto maintainer) {
        // Only resources from default organisation can be copied keeping maintainer
        return SharedDsdSecurityUtils.canCopyDataStructureDefinition(MetamacSrmWeb.getCurrentUser()) && org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(maintainer);
    }

    // PRIMARY MEASURE

    public static boolean canUpdatePrimaryMeasure(ProcStatusEnum procStatus, String operationCode) {
        return SharedDsdSecurityUtils.canUpdatePrimaryMeasure(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
    }

    // DIMENSIONS

    public static boolean canCreateDimension(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateDimensions(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    public static boolean canUpdateDimension(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateDimensions(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode);
    }

    public static boolean canDeleteDimension(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateDimensions(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    public static boolean canAlterOrderDimension(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        return SharedDsdSecurityUtils.canUpdateDimensions(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), null)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    // ATTRIBUTES

    public static boolean canCreateAttribute(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateAttributes(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    public static boolean canUpdateAttribute(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateAttributes(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode);
    }

    public static boolean canAlterOrderAttribute(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateAttributes(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    public static boolean canDeleteAttribute(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateAttributes(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    // GROUP KEYS

    public static boolean canCreateGroupKeys(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateGroupKeys(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    public static boolean canUpdateGroupKeys(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateGroupKeys(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode);
    }

    public static boolean canDeleteGroupKeys(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        // Maintainer is checked because the structure of an imported resource can not be modified
        String operationCode = CommonUtils.getStatisticalOperationCodeFromDsd(dataStructureDefinitionMetamacDto);
        return SharedDsdSecurityUtils.canUpdateGroupKeys(MetamacSrmWeb.getCurrentUser(), dataStructureDefinitionMetamacDto.getLifeCycle().getProcStatus(), operationCode)
                && org.siemac.metamac.srm.web.client.utils.CommonUtils.canSdmxMetadataAndStructureBeModified(dataStructureDefinitionMetamacDto);
    }

    // CATEGORISATIONS

    public static boolean canCreateCategorisationForDataStructureDefinition(ProcStatusEnum procStatus, String operationCode) {
        return SharedDsdSecurityUtils.canModifyCategorisationForDataStructureDefinition(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
    }

    public static boolean canDeleteCategorisationForDataStructureDefinition(ProcStatusEnum procStatus, String operationCode, CategorisationDto categorisationDto) {

        if (BooleanUtils.isTrue(categorisationDto.getFinalLogic())) {

            // if it is final, can NEVER be deleted
            return false;

        } else {

            if (org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(categorisationDto.getMaintainer())) {

                return SharedDsdSecurityUtils.canModifyCategorisationForDataStructureDefinition(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);

            } else {

                // if it does not have the default maintainer, can NEVER be deleted
                return false;
            }
        }
    }

    public static boolean canCancelCategorisationValidityForDataStructureDefinition(ProcStatusEnum procStatus, String operationCode, CategorisationDto categorisationDto) {

        if (categorisationDto.getValidTo() != null) { // The validity has been canceled previously
            return false;
        }

        // Only categorisations of default maintainer can be canceled

        if (org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(categorisationDto.getMaintainer())) {
            return SharedDsdSecurityUtils.canModifyCategorisationForDataStructureDefinition(MetamacSrmWeb.getCurrentUser(), procStatus, operationCode);
        } else {
            return false;
        }
    }

    public static boolean canExportCategorisationForDataStructureDefinition(CategorisationDto categorisationDto) {
        return TasksClientSecurityUtils.canExportResource(categorisationDto.getVersionLogic());
    }
}
