package org.siemac.metamac.srm.web.client.utils;

import org.siemac.metamac.web.common.client.utils.I18nMessages;


public class SrmEnumMessages {

    public static final String ACCESS_TYPE_ENUM_PREFIX                   = "accessTypeEnum";
    public static final String CONCEPT_ROLE_ENUM_PREFIX                  = "conceptRoleEnum";
    public static final String CONCEPT_SCHEME_TYPE_ENUM_PREFIX           = "conceptSchemeTypeEnum";
    public static final String FACET_VALUE_TYPE_ENUM_PREFIX              = "facetValueTypeEnum";
    public static final String NORMALIZATION_TYPE_ENUM_PREFIX            = "normalizationTypeEnum";
    public static final String ORGANISATION_SCHEME_TYPE_ENUM_PREFIX      = "organisationSchemeTypeEnum";
    public static final String ORGANISATION_TYPE_ENUM_PREFIX             = "organisationTypeEnum";
    public static final String PROC_STATUS_ENUM_PREFIX                   = "procStatusEnum";
    public static final String QUANTITY_INDEX_BASE_TYPE_ENUM_PREFIX      = "quantityIndexBaseTypeEnum";
    public static final String QUANTITY_TYPE_ENUM_PREFIX                 = "quantityTypeEnum";
    public static final String QUANTITY_UNIT_SYMBOL_POSITION_ENUM_PREFIX = "quantityUnitSymbolPositionEnum";
    public static final String REPRESENTATION_TYPE_ENUM_PREFIX           = "representationTypeEnum";
    public static final String SPECIAL_ATTRIBUTE_TYPE_ENUM_PREFIX        = "specialAttributeTypeEnum";
    public static final String SPECIAL_DIMENSION_TYPE_ENUM_PREFIX        = "specialDimensionTypeEnum";
    public static final String STRUCTURE_PARAMETER_DETAIL_ENUM_PREFIX    = "structureParameterDetailEnum";
    public static final String STRUCTURE_PARAMETER_REFERENCES_ENUM_PREFIX = "structureParameterReferencesEnum";
    public static final String TYPE_DIMENSION_COMPONENT_PREFIX           = "typeDimensionComponent";
    public static final String TYPE_RELATIONSHIP_PREFIX                  = "typeRelationship";
    public static final String USAGE_STATUS_PREFIX                       = "usageStatus";
    public static final String VARIABLE_ELEMENT_OPERATION_TYPE_ENUM_PREFIX = "variableElementOperationTypeEnum";
    public static final String VARIABLE_ELEMENT_SHAPE_TYPE_ENUM_PREFIX   = "variableElementShapeTypeEnum";
    public static final String VERSION_TYPE_ENUM_PREFIX                  = "versionTypeEnum";


    public static String getName(String keyPrefix, Enum enumValue) {
        if (enumValue == null) {
            return null;
        }
        return I18nMessages.get(keyPrefix + enumValue.name(), enumValue.name());
    }
}
