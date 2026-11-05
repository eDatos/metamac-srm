package org.siemac.metamac.srm.web.dsd.utils;

// An exclusion is not an impediment: the button stays visible, the action runs over the eligible subset, and the excluded DSDs are reported, never dropped silently
public enum DsdBulkExclusionReasonEnum {

    TEMPORAL_VERSION,

    NON_DEFAULT_MAINTAINER;
}
