package org.siemac.metamac.srm.web.client.utils;

import org.siemac.metamac.srm.web.client.utils.SrmEnumMessages;

import java.util.LinkedHashMap;

import org.siemac.metamac.core.common.enume.domain.VersionTypeEnum;
import org.siemac.metamac.core.common.util.shared.StringUtils;
import org.siemac.metamac.core.common.util.shared.VersionUtil;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.client.enums.ExportDetailEnum;
import org.siemac.metamac.srm.web.client.enums.ExportReferencesEnum;
import org.siemac.metamac.srm.web.shared.utils.SrmSharedTokens;
import org.siemac.metamac.web.common.client.utils.InternationalStringUtils;

import com.arte.statistic.sdmx.srm.core.common.service.utils.shared.SdmxSrmSharedUtils;
import com.arte.statistic.sdmx.srm.core.common.service.utils.shared.SdmxVersionUtils;
import com.arte.statistic.sdmx.v2_1.domain.dto.common.RelatedResourceDto;
import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;
import com.arte.statistic.sdmx.v2_1.domain.dto.srm.NameableArtefactDto;
import com.arte.statistic.sdmx.v2_1.domain.enume.srm.domain.RepresentationTypeEnum;
import com.google.gwt.http.client.URL;

public class CommonUtils {

    private static String metamacAllowedImageExtensions;

    public static void setMetamacAllowedImageExtensions(String imageExtensions) {
        metamacAllowedImageExtensions = imageExtensions;
    }

    public static String getMetamacAllowedImageExtensions() {
        return metamacAllowedImageExtensions;
    }

    // EXPORT

    // LIFE CYCLE

    public static String getProcStatusName(ProcStatusEnum procStatus) {
        return procStatus != null ? SrmEnumMessages.getName(SrmEnumMessages.PROC_STATUS_ENUM_PREFIX, procStatus) : null;
    }

    // REPRESENTATION

    public static String getTypeRepresentationName(RepresentationTypeEnum typeRepresentationEnum) {
        return typeRepresentationEnum != null ? SrmEnumMessages.getName(SrmEnumMessages.REPRESENTATION_TYPE_ENUM_PREFIX, typeRepresentationEnum) : null;
    }

    // VALIDATION UTILS

    public static boolean isMaintainableArtefactPublished(ProcStatusEnum procStatus) {
        return ProcStatusEnum.INTERNALLY_PUBLISHED.equals(procStatus) || ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(procStatus);
    }

    public static boolean isMaintainableArtefactInProductionValidationOrGreaterProcStatus(ProcStatusEnum procStatus) {
        return ProcStatusEnum.PRODUCTION_VALIDATION.equals(procStatus) || ProcStatusEnum.DIFFUSION_VALIDATION.equals(procStatus) || ProcStatusEnum.INTERNALLY_PUBLISHED.equals(procStatus)
                || ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(procStatus);
    }

    public static boolean isInitialVersion(String versionLogic) {
        return SdmxVersionUtils.PATTERN_XX_YYY_INITIAL_VERSION.equals(versionLogic);
    }

    public static boolean canCodeBeEdited(ProcStatusEnum procStatus, String versionLogic) {
        return !org.siemac.metamac.srm.web.client.utils.CommonUtils.isMaintainableArtefactPublished(procStatus) && org.siemac.metamac.srm.web.client.utils.CommonUtils.isInitialVersion(versionLogic);
    }

    // FORMAT UTILS

    public static String getResourceTitle(NameableArtefactDto nameableArtefactDto) {
        String defaultLocalisedString = InternationalStringUtils.getLocalisedString(nameableArtefactDto.getName());
        return defaultLocalisedString != null ? defaultLocalisedString : StringUtils.EMPTY;
    }

    // MAINTAINER UTILS

    private static boolean isDefaultMaintainer(String maintainerUrn) {
        return StringUtils.equals(maintainerUrn, MetamacSrmWeb.getDefaultMaintainer().getUrn());
    }

    public static boolean isDefaultMaintainer(RelatedResourceDto maintainer) {
        if (maintainer != null) {
            return isDefaultMaintainer(maintainer.getUrn());
        }
        return false;
    }

    public static boolean hasDefaultMaintainerOrIsAgencySchemeSdmxResource(MaintainableArtefactDto maintainableArtefactDto) {
        return hasDefaultMaintainerOrIsAgencySchemeSdmxResource(maintainableArtefactDto.getUrn(), maintainableArtefactDto.getMaintainer());
    }

    public static boolean hasDefaultMaintainerOrIsAgencySchemeSdmxResource(String urn, RelatedResourceDto maintainer) {
        if (SdmxSrmSharedUtils.isAgencySchemeSdmx(urn)) {
            return true;
        }
        return isDefaultMaintainer(maintainer);
    }

    /**
     * Returns true if the artefactDto belongs to the default maintainer, and the version is not a temporal one
     * 
     * @param artefactDto
     * @return
     */
    public static boolean canSdmxMetadataAndStructureBeModified(MaintainableArtefactDto artefactDto) {
        return canSdmxMetadataAndStructureBeModified(artefactDto.getUrn(), artefactDto.getMaintainer(), artefactDto.getVersionLogic(), true);
    }

    public static boolean canSdmxMetadataAndStructureBeModified(MaintainableArtefactDto artefactDto, boolean checkTemporalVersion) {
        return canSdmxMetadataAndStructureBeModified(artefactDto.getUrn(), artefactDto.getMaintainer(), artefactDto.getVersionLogic(), checkTemporalVersion);
    }

    public static boolean canSdmxMetadataAndStructureBeModified(String urn, RelatedResourceDto maintainer, String versionLogic, boolean checkTemporalVersion) {
        return hasDefaultMaintainerOrIsAgencySchemeSdmxResource(urn, maintainer) && (!checkTemporalVersion || !VersionUtil.isTemporalVersion(versionLogic));
    }

    // EXPORTATION UTILS

    public static void downloadFile(String fileName) {
        StringBuffer url = new StringBuffer();
        url.append(URL.encode(MetamacSrmWeb.getRelativeURL(SrmSharedTokens.FILE_DOWNLOAD_DIR_PATH)));
        url.append("?").append(URL.encode(SrmSharedTokens.PARAM_FILE_NAME)).append("=").append(URL.encode(fileName));
        downloadUrl(url.toString());
    }

    private static native void downloadUrl(String url) /*-{
		$wnd.location = url;
    }-*/;

}
