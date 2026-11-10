package org.siemac.metamac.srm.web.dsd.view.handlers;

import java.util.List;

import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.client.enums.ExportDetailEnum;
import org.siemac.metamac.srm.web.client.enums.ExportReferencesEnum;
import org.siemac.metamac.srm.web.dsd.utils.DsdBulkSelection;
import org.siemac.metamac.srm.web.shared.criteria.DataStructureDefinitionWebCriteria;
import org.siemac.metamac.web.common.client.view.handlers.BaseUiHandlers;

public interface DsdListUiHandlers extends BaseUiHandlers {

    void retrieveDsdList(int firstResult, int maxResults, DataStructureDefinitionWebCriteria criteria);
    void goToDsd(String urn);
    void saveDsd(DataStructureDefinitionMetamacDto dataStructureDefinitionDto);
    void deleteDsds(List<String> urns);

    void retrieveStatisticalOperations(int firstResult, int maxResults, String criteria);

    void exportDsds(List<String> urns, ExportDetailEnum infoAmount, ExportReferencesEnum references);

    void cancelValidity(List<String> urns);

    /**
     * Runs a life cycle transition over several DSDs.
     *
     * @param urns only the eligible ones; the excluded DSDs never reach the server
     * @param nextProcStatus target state, which discriminates the five actions
     * @param selection the whole selection, so that the final report can account for the excluded ones too
     */
    void updateDsdsProcStatus(List<String> urns, ProcStatusEnum nextProcStatus, DsdBulkSelection selection);

    // Search
    void retrieveStatisticalOperationsForSearchSection(int firstResult, int maxResults, String criteria);
    void retrieveDimensionConceptsForSearchSection(int firstResult, int maxResults, String criteria);
    void retrieveAttributeConceptsForSearchSection(int firstResult, int maxResults, String criteria);
    void retrieveCodelistForSearchSection(int firstResult, int maxResults, String criteria);
}
