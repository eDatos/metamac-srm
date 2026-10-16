package org.siemac.metamac.srm.web.dsd.utils;

/**
 * Why a selected DSD is left out of a bulk life cycle operation.
 * <p>
 * An exclusion is not an impediment: the button stays visible, the action runs over the eligible subset and the excluded ones are reported, both before running and in the final report. A DSD is never
 * dropped silently.
 * </p>
 */
public enum DsdBulkExclusionReasonEnum {

    /**
     * Publishing a temporal version internally merges it, renames its URN and, when the original version was externally published, chains an external publication nobody asked for. That is legitimate
     * from the detail page, where it is the way to consolidate a version, but it has no place in a bulk operation.
     */
    TEMPORAL_VERSION,

    /**
     * Publishing internally an artefact of a foreign maintainer asks whether it must replace the current latest final version. That question cannot be asked resource by resource in a bulk operation,
     * so those DSDs are published one by one from their detail page.
     */
    NON_DEFAULT_MAINTAINER;
}
