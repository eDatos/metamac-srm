package org.siemac.metamac.srm.web.dsd.utils;

/**
 * Why a selected DSD is left out of a bulk life cycle operation.
 * <p>
 * An exclusion is not an impediment: the button stays visible, the action runs over the eligible subset and the excluded ones are reported, both before running and in the final report. A DSD is never
 * dropped silently.
 * </p>
 */
public enum DsdBulkExclusionReasonEnum {

    TEMPORAL_VERSION,

    NON_DEFAULT_MAINTAINER;
}
