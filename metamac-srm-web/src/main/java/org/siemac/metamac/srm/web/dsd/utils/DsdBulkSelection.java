package org.siemac.metamac.srm.web.dsd.utils;

import java.util.ArrayList;
import java.util.List;

/**
 * A selection of DSDs split into the ones a bulk action can be run over and the ones left out, keeping the reason of every exclusion so that it can be explained to the user.
 * <p>
 * Only the eligible URNs are sent to the server: the server never learns about the excluded ones, which is why the counts travel to the presenter to be added to the final report.
 * </p>
 */
public class DsdBulkSelection {

    private final List<String>                    eligibleUrns              = new ArrayList<String>();
    private int                                   temporalVersionCount      = 0;
    private int                                   nonDefaultMaintainerCount = 0;

    public void addEligible(String urn) {
        eligibleUrns.add(urn);
    }

    public void addExcluded(DsdBulkExclusionReasonEnum reason) {
        if (DsdBulkExclusionReasonEnum.TEMPORAL_VERSION.equals(reason)) {
            temporalVersionCount++;
        } else if (DsdBulkExclusionReasonEnum.NON_DEFAULT_MAINTAINER.equals(reason)) {
            nonDefaultMaintainerCount++;
        }
    }

    public List<String> getEligibleUrns() {
        return eligibleUrns;
    }

    public int getExcludedCount(DsdBulkExclusionReasonEnum reason) {
        if (DsdBulkExclusionReasonEnum.TEMPORAL_VERSION.equals(reason)) {
            return temporalVersionCount;
        } else if (DsdBulkExclusionReasonEnum.NON_DEFAULT_MAINTAINER.equals(reason)) {
            return nonDefaultMaintainerCount;
        }
        return 0;
    }

    public boolean hasExclusions() {
        return temporalVersionCount > 0 || nonDefaultMaintainerCount > 0;
    }

    /**
     * Whether there is nothing left to do, in which case the button must be hidden: pressing it would do nothing at all.
     */
    public boolean isEmpty() {
        return eligibleUrns.isEmpty();
    }
}
