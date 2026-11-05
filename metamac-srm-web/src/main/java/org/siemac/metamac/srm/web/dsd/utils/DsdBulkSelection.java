package org.siemac.metamac.srm.web.dsd.utils;

import java.util.ArrayList;
import java.util.List;

import org.siemac.metamac.srm.web.client.MetamacSrmWeb;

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

    public boolean hasExclusions() {
        return temporalVersionCount > 0 || nonDefaultMaintainerCount > 0;
    }

    /**
     * The sentences explaining what was left out, in the single wording used both before running the action and in its final report.
     */
    public String buildExclusionsText() {
        StringBuilder text = new StringBuilder();
        if (temporalVersionCount > 0) {
            text.append(" ").append(MetamacSrmWeb.getMessages().dsdsBulkExcludedTemporalVersion(String.valueOf(temporalVersionCount)));
        }
        if (nonDefaultMaintainerCount > 0) {
            text.append(" ").append(MetamacSrmWeb.getMessages().dsdsBulkExcludedNonDefaultMaintainer(String.valueOf(nonDefaultMaintainerCount)));
        }
        return text.toString();
    }

    /**
     * Whether there is nothing left to do, in which case the button must be hidden: pressing it would do nothing at all.
     */
    public boolean isEmpty() {
        return eligibleUrns.isEmpty();
    }
}
