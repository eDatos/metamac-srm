package org.siemac.metamac.srm.web.concept.widgets;

import org.siemac.metamac.srm.web.client.representation.widgets.BaseFacetForm;
import org.siemac.metamac.srm.web.client.utils.FacetFormUtils;
import org.siemac.metamac.srm.web.client.utils.SrmEnumMessages;

import com.arte.statistic.sdmx.v2_1.domain.enume.srm.domain.FacetValueTypeEnum;

public class ConceptFacetForm extends BaseFacetForm {

    public ConceptFacetForm() {
        textType.setEnumValueMap(FacetFormUtils.getConceptFacetValueTypeEnums().toArray(new FacetValueTypeEnum[0]), SrmEnumMessages.FACET_VALUE_TYPE_ENUM_PREFIX);
    }
}
