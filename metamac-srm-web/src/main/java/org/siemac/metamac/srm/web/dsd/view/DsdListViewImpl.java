package org.siemac.metamac.srm.web.dsd.view;

import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getConstants;
import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getMessages;

import java.util.List;

import org.siemac.metamac.core.common.util.shared.VersionUtil;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacBasicDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.client.constants.SrmWebConstants;
import org.siemac.metamac.srm.web.client.enums.ExportDetailEnum;
import org.siemac.metamac.srm.web.client.enums.ExportReferencesEnum;
import org.siemac.metamac.srm.web.client.model.record.DsdRecord;
import org.siemac.metamac.srm.web.client.resources.GlobalResources;
import org.siemac.metamac.srm.web.client.view.LifeCycleBaseListViewImpl;
import org.siemac.metamac.srm.web.client.widgets.ConfirmationWindow;
import org.siemac.metamac.srm.web.client.widgets.DsdPaginatedListGrid;
import org.siemac.metamac.srm.web.dsd.model.ds.DataStructureDefinitionDS;
import org.siemac.metamac.srm.web.dsd.presenter.DsdListPresenter;
import org.siemac.metamac.srm.web.dsd.utils.CommonUtils;
import org.siemac.metamac.srm.web.dsd.utils.DsdBulkExclusionReasonEnum;
import org.siemac.metamac.srm.web.dsd.utils.DsdBulkSelection;
import org.siemac.metamac.srm.web.dsd.utils.DsdClientSecurityUtils;
import org.siemac.metamac.srm.web.dsd.view.handlers.DsdListUiHandlers;
import org.siemac.metamac.srm.web.dsd.widgets.DsdSearchSectionStack;
import org.siemac.metamac.srm.web.dsd.widgets.ExportSdmxResourceWindow;
import org.siemac.metamac.srm.web.dsd.widgets.NewDsdWindow;
import org.siemac.metamac.srm.web.shared.code.GetCodelistsResult;
import org.siemac.metamac.srm.web.shared.concept.GetConceptsResult;
import org.siemac.metamac.srm.web.shared.concept.GetStatisticalOperationsResult;
import org.siemac.metamac.srm.web.shared.criteria.DataStructureDefinitionWebCriteria;
import org.siemac.metamac.web.common.client.widgets.DeleteConfirmationWindow;
import org.siemac.metamac.web.common.client.widgets.actions.PaginatedAction;

import com.google.gwt.user.client.ui.Widget;
import com.google.inject.Inject;
import com.smartgwt.client.widgets.events.ClickEvent;
import com.smartgwt.client.widgets.events.ClickHandler;
import com.smartgwt.client.widgets.grid.ListGridRecord;
import com.smartgwt.client.widgets.grid.events.HasRecordClickHandlers;
import com.smartgwt.client.widgets.grid.events.RecordClickEvent;
import com.smartgwt.client.widgets.grid.events.RecordClickHandler;
import com.smartgwt.client.widgets.layout.VLayout;
import com.smartgwt.client.widgets.toolbar.ToolStrip;
import com.smartgwt.client.widgets.toolbar.ToolStripButton;

public class DsdListViewImpl extends LifeCycleBaseListViewImpl<DsdListUiHandlers> implements DsdListPresenter.DsdListView {

    private VLayout                  panel;

    private DsdPaginatedListGrid     dsdListGrid;

    private ToolStripButton          newToolStripButton;
    private ToolStripButton          deleteToolStripButton;
    private ToolStripButton          exportToolStripButton;
    private ToolStripButton          cancelValidityButton;
    private ToolStripButton          sendToProductionValidationButton;
    private ToolStripButton          sendToDiffusionValidationButton;
    private ToolStripButton          rejectValidationButton;
    private ToolStripButton          publishInternallyButton;
    private ToolStripButton          publishExternallyButton;

    private NewDsdWindow             newDsdWindow;
    private DeleteConfirmationWindow deleteConfirmationWindow;

    private DsdSearchSectionStack    searchSectionStack;

    @Inject
    public DsdListViewImpl() {
        super();
        panel = new VLayout();

        // ············
        // List of DSDs
        // ············

        // ToolStrip

        newToolStripButton = new ToolStripButton(MetamacSrmWeb.getConstants().actionNew(), org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE.newListGrid().getURL());
        newToolStripButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                newDsdWindow = new NewDsdWindow(getUiHandlers());
                newDsdWindow.getSave().addClickHandler(new com.smartgwt.client.widgets.form.fields.events.ClickHandler() {

                    @Override
                    public void onClick(com.smartgwt.client.widgets.form.fields.events.ClickEvent event) {
                        if (newDsdWindow.validateForm()) {
                            getUiHandlers().saveDsd(newDsdWindow.getNewDsd());
                            newDsdWindow.destroy();
                        }
                    }
                });
            }
        });
        newToolStripButton.setVisible(DsdClientSecurityUtils.canCreateDsd());

        exportToolStripButton = new ToolStripButton(MetamacSrmWeb.getConstants().actionExportSdmxMl(),
                org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE.exportResource().getURL());
        registerSelectionDependentButton(exportToolStripButton);
        exportToolStripButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                List<String> urns = getSelectedDsdUrns();
                if (!urns.isEmpty()) {
                    showExportationWindow(urns);
                }
            }

            protected void showExportationWindow(final List<String> urns) {
                new ExportSdmxResourceWindow() {

                    @Override
                    protected void startExportation(ExportDetailEnum infoAmount, ExportReferencesEnum references) {
                        getUiHandlers().exportDsds(urns, infoAmount, references);
                    }
                };
            }
        });

        deleteConfirmationWindow = new DeleteConfirmationWindow(MetamacSrmWeb.getConstants().dsdDeleteConfirmationTitle(), MetamacSrmWeb.getConstants().dsdDeleteConfirmation());
        deleteConfirmationWindow.setVisible(false);

        deleteToolStripButton = new ToolStripButton(MetamacSrmWeb.getConstants().actionDelete(), org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE.deleteListGrid().getURL());
        registerSelectionDependentButton(deleteToolStripButton);
        deleteToolStripButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                deleteConfirmationWindow.show();
            }
        });

        cancelValidityButton = new ToolStripButton(getConstants().lifeCycleCancelValidity(), org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE.disable().getURL());
        registerSelectionDependentButton(cancelValidityButton);
        cancelValidityButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                getUiHandlers().cancelValidity(getSelectedDsdUrns());
            }
        });

        sendToProductionValidationButton = createLifeCycleButton(getConstants().lifeCycleSendToProductionValidation(), GlobalResources.RESOURCE.validateProduction().getURL(),
                ProcStatusEnum.PRODUCTION_VALIDATION);
        sendToDiffusionValidationButton = createLifeCycleButton(getConstants().lifeCycleSendToDiffusionValidation(), GlobalResources.RESOURCE.validateDiffusion().getURL(),
                ProcStatusEnum.DIFFUSION_VALIDATION);
        rejectValidationButton = createLifeCycleButton(getConstants().lifeCycleRejectValidation(), GlobalResources.RESOURCE.reject().getURL(), ProcStatusEnum.VALIDATION_REJECTED);
        publishInternallyButton = createLifeCycleButton(getConstants().lifeCyclePublishInternally(), GlobalResources.RESOURCE.internalPublish().getURL(), ProcStatusEnum.INTERNALLY_PUBLISHED);
        publishExternallyButton = createLifeCycleButton(getConstants().lifeCyclePublishExternally(), GlobalResources.RESOURCE.externalPublish().getURL(), ProcStatusEnum.EXTERNALLY_PUBLISHED);

        ToolStrip dsdGridToolStrip = new ToolStrip();
        dsdGridToolStrip.setWidth100();
        dsdGridToolStrip.addButton(newToolStripButton);
        dsdGridToolStrip.addButton(deleteToolStripButton);
        dsdGridToolStrip.addButton(cancelValidityButton);
        dsdGridToolStrip.addButton(exportToolStripButton);
        dsdGridToolStrip.addButton(sendToProductionValidationButton);
        dsdGridToolStrip.addButton(sendToDiffusionValidationButton);
        dsdGridToolStrip.addButton(rejectValidationButton);
        dsdGridToolStrip.addButton(publishInternallyButton);
        dsdGridToolStrip.addButton(publishExternallyButton);

        // Search

        searchSectionStack = new DsdSearchSectionStack();

        // DSD ListGrid

        dsdListGrid = new DsdPaginatedListGrid(SrmWebConstants.SCHEME_LIST_MAX_RESULTS, new PaginatedAction() {

            @Override
            public void retrieveResultSet(int firstResult, int maxResults) {
                getUiHandlers().retrieveDsdList(firstResult, maxResults, searchSectionStack.getDataStructureDefinitionWebCriteria());
            }
        });
        dsdListGrid.getListGrid().addSelectionChangedHandler(createSelectionChangedHandler(dsdListGrid.getListGrid()));
        dsdListGrid.getListGrid().addRecordClickHandler(new RecordClickHandler() {

            @Override
            public void onRecordClick(RecordClickEvent event) {
                if (event.getFieldNum() != 0) { // CheckBox is not clicked
                    String urn = ((DsdRecord) event.getRecord()).getAttribute(DataStructureDefinitionDS.URN);
                    getUiHandlers().goToDsd(urn);
                }
            }
        });
        dsdListGrid.setHeight100();

        panel.addMember(dsdGridToolStrip);
        panel.addMember(searchSectionStack);
        panel.addMember(dsdListGrid);
    }

    @Override
    public Widget asWidget() {
        return panel;
    }

    @Override
    public void setUiHandlers(DsdListUiHandlers uiHandlers) {
        super.setUiHandlers(uiHandlers);
        dsdListGrid.setUiHandlers(uiHandlers);
        searchSectionStack.setUiHandlers(uiHandlers);
    }

    @Override
    public void setDsds(List<DataStructureDefinitionMetamacBasicDto> dataStructureDefinitionDtos, int firstResult, int totalResults) {
        dsdListGrid.setDsds(dataStructureDefinitionDtos, firstResult, totalResults);
        hideSelectionDependentButtons();
    }

    @Override
    public HasRecordClickHandlers getSelectedDsd() {
        return dsdListGrid.getListGrid();
    }

    @Override
    public com.smartgwt.client.widgets.events.HasClickHandlers getDelete() {
        return deleteConfirmationWindow.getYesButton();
    }

    @Override
    public List<String> getSelectedDsdUrns() {
        return getSelectedUrns(dsdListGrid.getListGrid());
    }

    @Override
    public void onNewDsdCreated() {
        dsdListGrid.goToLastPageAfterCreate();
    }

    @Override
    public void clearSearchSection() {
        searchSectionStack.clearSearchSection();
    }

    @Override
    public void setOperations(GetStatisticalOperationsResult result) {
        if (newDsdWindow != null) {
            newDsdWindow.setOperations(result);
        }
    }

    @Override
    public void setOperationsForSearchSection(GetStatisticalOperationsResult result) {
        searchSectionStack.setOperations(result);
    }

    @Override
    public void setDimensionConceptsForSearchSection(GetConceptsResult result) {
        searchSectionStack.setDimensionConcepts(result);
    }

    @Override
    public void setAttributeConceptsForSearchSection(GetConceptsResult result) {
        searchSectionStack.setAttributeConcepts(result);
    }

    @Override
    public void setCodelistsForSearchSection(GetCodelistsResult result) {
        searchSectionStack.setCodelist(result);
    }

    @Override
    public DataStructureDefinitionWebCriteria getDataStructureDefinitionWebCriteria() {
        return searchSectionStack.getDataStructureDefinitionWebCriteria();
    }

    /**
     * Builds the five life cycle buttons. Each one is shown when every selected DSD allows its action, and pressing it always asks for confirmation before anything happens.
     */
    private ToolStripButton createLifeCycleButton(String title, String icon, final ProcStatusEnum nextProcStatus) {
        ToolStripButton button = new ToolStripButton(title, icon);
        registerSelectionDependentButton(button);
        button.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                final DsdBulkSelection selection = splitSelection(nextProcStatus);
                if (selection.isEmpty()) {
                    return;
                }
                ConfirmationWindow confirmationWindow = new ConfirmationWindow(getConstants().lifeCycleProcStatus(), buildConfirmationMessage(nextProcStatus, selection));
                confirmationWindow.getYesButton().addClickHandler(new ClickHandler() {

                    @Override
                    public void onClick(ClickEvent event) {
                        getUiHandlers().updateDsdsProcStatus(selection.getEligibleUrns(), nextProcStatus, selection);
                    }
                });
            }
        });
        return button;
    }

    /**
     * Splits the selection into the DSDs the action can be run over and the ones left out, keeping why.
     * <p>
     * Temporal versions never take part in a bulk action, and DSDs of a foreign maintainer are left out of the internal publication only, because that is the one that would need to ask per resource
     * whether the new version replaces the current latest final one.
     * </p>
     */
    private DsdBulkSelection splitSelection(ProcStatusEnum nextProcStatus) {
        DsdBulkSelection selection = new DsdBulkSelection();
        ListGridRecord[] records = dsdListGrid.getListGrid().getSelectedRecords();
        if (records == null) {
            return selection;
        }
        for (int i = 0; i < records.length; i++) {
            DataStructureDefinitionMetamacBasicDto dsd = ((DsdRecord) records[i]).getDsdBasicDto();
            DsdBulkExclusionReasonEnum reason = getExclusionReason(dsd, nextProcStatus);
            if (reason != null) {
                selection.addExcluded(reason);
            } else {
                selection.addEligible(dsd.getUrn());
            }
        }
        return selection;
    }

    /**
     * Why a DSD would be left out of the given bulk action, or {@code null} if it is eligible. The single rule behind {@link #splitSelection} and {@link #hasEligibleRecord}.
     */
    private DsdBulkExclusionReasonEnum getExclusionReason(DataStructureDefinitionMetamacBasicDto dsd, ProcStatusEnum nextProcStatus) {
        if (VersionUtil.isTemporalVersion(dsd.getVersionLogic())) {
            return DsdBulkExclusionReasonEnum.TEMPORAL_VERSION;
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus) && !org.siemac.metamac.srm.web.client.utils.CommonUtils.isDefaultMaintainer(dsd.getMaintainer())) {
            return DsdBulkExclusionReasonEnum.NON_DEFAULT_MAINTAINER;
        }
        return null;
    }

    private String buildConfirmationMessage(ProcStatusEnum nextProcStatus, DsdBulkSelection selection) {
        String eligibleCount = String.valueOf(selection.getEligibleUrns().size());
        String message = null;
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(nextProcStatus)) {
            message = getMessages().dsdsBulkSendToProductionValidationConfirmation(eligibleCount);
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(nextProcStatus)) {
            message = getMessages().dsdsBulkSendToDiffusionValidationConfirmation(eligibleCount);
        } else if (ProcStatusEnum.VALIDATION_REJECTED.equals(nextProcStatus)) {
            message = getMessages().dsdsBulkRejectValidationConfirmation(eligibleCount);
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            message = getMessages().dsdsBulkPublishInternallyConfirmation(eligibleCount);
        } else {
            message = getMessages().dsdsBulkPublishExternallyConfirmation(eligibleCount);
        }

        // The excluded ones are announced before running, never after the fact
        int temporalVersionCount = selection.getExcludedCount(DsdBulkExclusionReasonEnum.TEMPORAL_VERSION);
        if (temporalVersionCount > 0) {
            message = message + " " + getMessages().dsdsBulkExcludedTemporalVersion(String.valueOf(temporalVersionCount));
        }
        int nonDefaultMaintainerCount = selection.getExcludedCount(DsdBulkExclusionReasonEnum.NON_DEFAULT_MAINTAINER);
        if (nonDefaultMaintainerCount > 0) {
            message = message + " " + getMessages().dsdsBulkExcludedNonDefaultMaintainer(String.valueOf(nonDefaultMaintainerCount));
        }
        return message;
    }

    /**
     * Shows a life cycle button when every selected DSD allows the action and the eligible subset is not empty: if everything selected is excluded there is nothing to do, so the button is hidden.
     */
    private void showLifeCycleButtonIfApplicable(ToolStripButton button, ListGridRecord[] records, final ProcStatusEnum nextProcStatus) {
        boolean allowed = allRecordsMatch(records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                return DsdClientSecurityUtils.canChangeDsdProcStatusTo(((DsdRecord) record).getDsdBasicDto(), nextProcStatus);
            }
        });
        if (allowed && hasEligibleRecord(records, nextProcStatus)) {
            button.show();
        } else {
            button.hide();
        }
    }

    /**
     * Whether at least one of the records would be eligible for the action, without building the full {@link DsdBulkSelection} breakdown that only the confirmation message needs.
     */
    private boolean hasEligibleRecord(ListGridRecord[] records, ProcStatusEnum nextProcStatus) {
        for (int i = 0; i < records.length; i++) {
            if (getExclusionReason(((DsdRecord) records[i]).getDsdBasicDto(), nextProcStatus) == null) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void updateSelectionDependentButtonsVisibility(ListGridRecord[] records) {
        showLifeCycleButtonIfApplicable(sendToProductionValidationButton, records, ProcStatusEnum.PRODUCTION_VALIDATION);
        showLifeCycleButtonIfApplicable(sendToDiffusionValidationButton, records, ProcStatusEnum.DIFFUSION_VALIDATION);
        showLifeCycleButtonIfApplicable(rejectValidationButton, records, ProcStatusEnum.VALIDATION_REJECTED);
        showLifeCycleButtonIfApplicable(publishInternallyButton, records, ProcStatusEnum.INTERNALLY_PUBLISHED);
        showLifeCycleButtonIfApplicable(publishExternallyButton, records, ProcStatusEnum.EXTERNALLY_PUBLISHED);

        showButtonIfAllRecordsMatch(deleteToolStripButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                DataStructureDefinitionMetamacBasicDto dsd = ((DsdRecord) record).getDsdBasicDto();
                return DsdClientSecurityUtils.canDeleteDsd(dsd.getLifeCycle().getProcStatus(), CommonUtils.getStatisticalOperationCodeFromDsd(dsd));
            }
        });

        // Do not show cancel validity button if the DSD is not published externally or if its validity has been canceled previously
        showButtonIfAllRecordsMatch(cancelValidityButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                return DsdClientSecurityUtils.canCancelDsdValidity(((DsdRecord) record).getDsdBasicDto());
            }
        });

        showButtonIfAllRecordsMatch(exportToolStripButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                return DsdClientSecurityUtils.canExportDsd(((DsdRecord) record).getDsdBasicDto().getVersionLogic());
            }
        });
    }

}
