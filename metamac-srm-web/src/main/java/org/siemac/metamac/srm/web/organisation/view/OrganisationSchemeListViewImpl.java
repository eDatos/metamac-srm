package org.siemac.metamac.srm.web.organisation.view;

import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getConstants;
import static org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE;

import java.util.List;

import org.siemac.metamac.srm.core.organisation.dto.OrganisationSchemeMetamacBasicDto;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.client.view.LifeCycleBaseListViewImpl;
import org.siemac.metamac.srm.web.client.constants.SrmWebConstants;
import org.siemac.metamac.srm.web.client.enums.ExportDetailEnum;
import org.siemac.metamac.srm.web.client.enums.ExportReferencesEnum;
import org.siemac.metamac.srm.web.client.utils.ResourceFieldUtils;
import org.siemac.metamac.srm.web.client.widgets.VersionableResourcePaginatedCheckListGrid;
import org.siemac.metamac.srm.web.dsd.widgets.ExportSdmxResourceWindow;
import org.siemac.metamac.srm.web.organisation.model.ds.OrganisationSchemeDS;
import org.siemac.metamac.srm.web.organisation.model.record.OrganisationSchemeRecord;
import org.siemac.metamac.srm.web.organisation.presenter.OrganisationSchemeListPresenter;
import org.siemac.metamac.srm.web.organisation.utils.OrganisationsClientSecurityUtils;
import org.siemac.metamac.srm.web.organisation.view.handlers.OrganisationSchemeListUiHandlers;
import org.siemac.metamac.srm.web.organisation.widgets.NewOrganisationSchemeWindow;
import org.siemac.metamac.srm.web.organisation.widgets.OrganisationSchemeSearchSectionStack;
import org.siemac.metamac.srm.web.shared.criteria.OrganisationSchemeWebCriteria;
import org.siemac.metamac.srm.web.shared.organisation.GetOrganisationSchemesResult;
import org.siemac.metamac.web.common.client.resources.GlobalResources;
import org.siemac.metamac.web.common.client.widgets.DeleteConfirmationWindow;
import org.siemac.metamac.web.common.client.widgets.actions.PaginatedAction;

import com.arte.statistic.sdmx.v2_1.domain.enume.organisation.domain.OrganisationSchemeTypeEnum;
import com.google.gwt.user.client.ui.Widget;
import com.google.inject.Inject;
import com.smartgwt.client.widgets.events.ClickEvent;
import com.smartgwt.client.widgets.events.ClickHandler;
import com.smartgwt.client.widgets.grid.ListGridRecord;
import com.smartgwt.client.widgets.grid.events.RecordClickEvent;
import com.smartgwt.client.widgets.grid.events.RecordClickHandler;
import com.smartgwt.client.widgets.layout.VLayout;
import com.smartgwt.client.widgets.toolbar.ToolStrip;
import com.smartgwt.client.widgets.toolbar.ToolStripButton;

public class OrganisationSchemeListViewImpl extends LifeCycleBaseListViewImpl<OrganisationSchemeListUiHandlers> implements OrganisationSchemeListPresenter.OrganisationSchemeListView {

    private VLayout                                   panel;

    private ToolStripButton                           newButton;
    private ToolStripButton                           deleteButton;
    private ToolStripButton                           exportButton;
    private ToolStripButton                           cancelValidityButton;

    private OrganisationSchemeSearchSectionStack      searchSectionStack;

    private VersionableResourcePaginatedCheckListGrid organisationSchemeList;

    private NewOrganisationSchemeWindow               newOrganisationSchemeWindow;
    private DeleteConfirmationWindow                  deleteConfirmationWindow;

    @Inject
    public OrganisationSchemeListViewImpl() {
        super();

        // ToolStrip

        ToolStrip toolStrip = new ToolStrip();
        toolStrip.setWidth100();

        newButton = new ToolStripButton(getConstants().actionNew(), RESOURCE.newListGrid().getURL());
        newButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                newOrganisationSchemeWindow = new NewOrganisationSchemeWindow(getConstants().organisationSchemeCreate());
                newOrganisationSchemeWindow.getSave().addClickHandler(new com.smartgwt.client.widgets.form.fields.events.ClickHandler() {

                    @Override
                    public void onClick(com.smartgwt.client.widgets.form.fields.events.ClickEvent event) {
                        if (newOrganisationSchemeWindow.validateForm()) {
                            getUiHandlers().createOrganisationScheme(newOrganisationSchemeWindow.getNewOrganisationSchemeDto());
                            newOrganisationSchemeWindow.destroy();
                        }
                    }
                });
            }
        });
        newButton.setVisible(OrganisationsClientSecurityUtils.canCreateOrganisationScheme());

        deleteButton = new ToolStripButton(getConstants().actionDelete(), RESOURCE.deleteListGrid().getURL());
        registerSelectionDependentButton(deleteButton);
        deleteButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                deleteConfirmationWindow.show();
            }
        });

        exportButton = new ToolStripButton(MetamacSrmWeb.getConstants().actionExportSdmxMl(), org.siemac.metamac.web.common.client.resources.GlobalResources.RESOURCE.exportResource().getURL());
        registerSelectionDependentButton(exportButton);
        exportButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                List<String> urns = getSelectedOrganisationSchemesUrns();
                if (!urns.isEmpty()) {
                    showExportationWindow(urns);
                }
            }

            protected void showExportationWindow(final List<String> urns) {
                new ExportSdmxResourceWindow() {

                    @Override
                    protected void startExportation(ExportDetailEnum infoAmount, ExportReferencesEnum references) {
                        getUiHandlers().exportOrganisationSchemes(urns, infoAmount, references);
                    }
                };
            }
        });

        cancelValidityButton = new ToolStripButton(getConstants().lifeCycleCancelValidity(), GlobalResources.RESOURCE.disable().getURL());
        registerSelectionDependentButton(cancelValidityButton);
        cancelValidityButton.addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                getUiHandlers().cancelValidity(getSelectedOrganisationSchemesUrns());
            }
        });

        toolStrip.addButton(newButton);
        toolStrip.addButton(deleteButton);
        toolStrip.addButton(cancelValidityButton);
        toolStrip.addButton(exportButton);

        // Search

        searchSectionStack = new OrganisationSchemeSearchSectionStack();

        // Organisations scheme list

        organisationSchemeList = new VersionableResourcePaginatedCheckListGrid(SrmWebConstants.SCHEME_LIST_MAX_RESULTS, new PaginatedAction() {

            @Override
            public void retrieveResultSet(int firstResult, int maxResults) {
                getUiHandlers().retrieveOrganisationSchemes(firstResult, maxResults, searchSectionStack.getOrganisationSchemeWebCriteria());
            }
        });
        organisationSchemeList.getListGrid().setDataSource(new OrganisationSchemeDS());
        organisationSchemeList.getListGrid().setUseAllDataSourceFields(false);
        organisationSchemeList.getListGrid().addSelectionChangedHandler(createSelectionChangedHandler(organisationSchemeList.getListGrid()));

        organisationSchemeList.getListGrid().addRecordClickHandler(new RecordClickHandler() {

            @Override
            public void onRecordClick(RecordClickEvent event) {
                if (event.getFieldNum() != 0) { // Clicking checkBox will be ignored
                    String urn = ((OrganisationSchemeRecord) event.getRecord()).getAttribute(OrganisationSchemeDS.URN);
                    OrganisationSchemeTypeEnum type = ((OrganisationSchemeRecord) event.getRecord()).getOrganisationSchemeBasicDto().getType();
                    getUiHandlers().goToOrganisationScheme(urn, type);
                }
            }
        });
        organisationSchemeList.getListGrid().setFields(ResourceFieldUtils.getOrganisationSchemeListGridFields());
        organisationSchemeList.setHeight100();

        deleteConfirmationWindow = new DeleteConfirmationWindow(getConstants().organisationSchemeDeleteConfirmationTitle(), getConstants().organisationSchemeDeleteConfirmation());
        deleteConfirmationWindow.setVisible(false);
        deleteConfirmationWindow.getYesButton().addClickHandler(new ClickHandler() {

            @Override
            public void onClick(ClickEvent event) {
                getUiHandlers().deleteOrganisationSchemes(getSelectedOrganisationSchemesUrns());
                deleteConfirmationWindow.hide();
            }
        });

        panel = new VLayout();
        panel.addMember(toolStrip);
        panel.addMember(searchSectionStack);
        panel.addMember(organisationSchemeList);
    }

    @Override
    public Widget asWidget() {
        return panel;
    }

    @Override
    public void setInSlot(Object slot, Widget content) {
        if (slot == OrganisationSchemeListPresenter.TYPE_SetContextAreaContentOrganisationsToolBar) {
            if (content != null) {
                panel.addMember(content, 0);
            }
        } else {
            // To support inheritance in your views it is good practice to call super.setInSlot when you can't handle the call.
            // Who knows, maybe the parent class knows what to do with this slot.
            super.setInSlot(slot, content);
        }
    }

    @Override
    public void setUiHandlers(OrganisationSchemeListUiHandlers uiHandlers) {
        super.setUiHandlers(uiHandlers);
        organisationSchemeList.setUiHandlers(uiHandlers);
        searchSectionStack.setUiHandlers(uiHandlers);
    }

    @Override
    public void clearSearchSection() {
        searchSectionStack.clearSearchSection();
    }

    @Override
    public void setOrganisationSchemesPaginatedList(GetOrganisationSchemesResult result) {
        setOrganisationSchemeList(result.getOrganisationSchemeMetamacDtos());
        organisationSchemeList.refreshPaginationInfo(result.getFirstResultOut(), result.getOrganisationSchemeMetamacDtos().size(), result.getTotalResults());
        hideSelectionDependentButtons();
    }

    @Override
    public OrganisationSchemeWebCriteria getOrganisationSchemeWebCriteria() {
        return searchSectionStack.getOrganisationSchemeWebCriteria();
    }

    private void setOrganisationSchemeList(List<OrganisationSchemeMetamacBasicDto> organisationSchemeMetamacDtos) {
        OrganisationSchemeRecord[] records = new OrganisationSchemeRecord[organisationSchemeMetamacDtos.size()];
        for (int i = 0; i < organisationSchemeMetamacDtos.size(); i++) {
            records[i] = org.siemac.metamac.srm.web.organisation.utils.OrganisationsRecordUtils.getOrganisationSchemeRecord(organisationSchemeMetamacDtos.get(i));
        }
        organisationSchemeList.getListGrid().setData(records);
    }

    @Override
    protected void updateSelectionDependentButtonsVisibility(ListGridRecord[] records) {
        showButtonIfAllRecordsMatch(deleteButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                OrganisationSchemeMetamacBasicDto organisationSchemeMetamacDto = ((OrganisationSchemeRecord) record).getOrganisationSchemeBasicDto();
                return OrganisationsClientSecurityUtils.canDeleteOrganisationScheme(organisationSchemeMetamacDto.getLifeCycle().getProcStatus());
            }
        });

        // Do not show cancel validity button if the organisation scheme is not published externally or if its validity has been canceled previously
        showButtonIfAllRecordsMatch(cancelValidityButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                OrganisationSchemeMetamacBasicDto organisationSchemeMetamacDto = ((OrganisationSchemeRecord) record).getOrganisationSchemeBasicDto();
                return OrganisationsClientSecurityUtils.canCancelOrganisationSchemeValidity(organisationSchemeMetamacDto);
            }
        });

        showButtonIfAllRecordsMatch(exportButton, records, new RecordPredicate() {

            @Override
            public boolean matches(ListGridRecord record) {
                OrganisationSchemeMetamacBasicDto organisationSchemeMetamacDto = ((OrganisationSchemeRecord) record).getOrganisationSchemeBasicDto();
                return OrganisationsClientSecurityUtils.canExportOrganisationScheme(organisationSchemeMetamacDto.getVersionLogic());
            }
        });
    }

    private List<String> getSelectedOrganisationSchemesUrns() {
        return getSelectedUrns(organisationSchemeList.getListGrid());
    }
}
