package org.siemac.metamac.srm.web.dsd.widgets;

import org.siemac.metamac.srm.web.client.representation.widgets.BaseFacetForm;
import org.siemac.metamac.srm.web.client.utils.FacetFormUtils;
import org.siemac.metamac.srm.web.client.utils.SrmEnumMessages;

import com.arte.statistic.sdmx.v2_1.domain.enume.srm.domain.FacetValueTypeEnum;

public class DsdFacetForm extends BaseFacetForm {

    public DsdFacetForm() {
        textType.setEnumValueMap(FacetFormUtils.getDsdFacetValueTypeEnums().toArray(new FacetValueTypeEnum[0]), SrmEnumMessages.FACET_VALUE_TYPE_ENUM_PREFIX);
    }
}
