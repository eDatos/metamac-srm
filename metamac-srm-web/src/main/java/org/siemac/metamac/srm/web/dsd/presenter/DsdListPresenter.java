package org.siemac.metamac.srm.web.dsd.presenter;

import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getConstants;
import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getMessages;

import java.util.ArrayList;
import java.util.List;

import org.siemac.metamac.core.common.util.shared.StringUtils;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacBasicDto;
import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.navigation.shared.NameTokens;
import org.siemac.metamac.srm.web.client.LoggedInGatekeeper;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.client.constants.SrmWebConstants;
import org.siemac.metamac.srm.web.client.enums.ExportDetailEnum;
import org.siemac.metamac.srm.web.client.enums.ExportReferencesEnum;
import org.siemac.metamac.srm.web.client.enums.ToolStripButtonEnum;
import org.siemac.metamac.srm.web.client.events.SelectMenuButtonEvent;
import org.siemac.metamac.srm.web.client.model.record.DsdRecord;
import org.siemac.metamac.srm.web.client.presenter.MainPagePresenter;
import org.siemac.metamac.srm.web.client.utils.MetamacWebCriteriaClientUtils;
import org.siemac.metamac.srm.web.client.utils.PlaceRequestUtils;
import org.siemac.metamac.srm.web.client.utils.WaitingAsyncCallbackHandlingExportResult;
import org.siemac.metamac.srm.web.dsd.view.handlers.DsdListUiHandlers;
import org.siemac.metamac.srm.web.dsd.utils.DsdBulkExclusionReasonEnum;
import org.siemac.metamac.srm.web.dsd.utils.DsdBulkSelection;
import org.siemac.metamac.srm.web.shared.ExportSDMXResourceAction;
import org.siemac.metamac.srm.web.shared.code.GetCodelistsAction;
import org.siemac.metamac.srm.web.shared.code.GetCodelistsResult;
import org.siemac.metamac.srm.web.shared.concept.GetConceptsAction;
import org.siemac.metamac.srm.web.shared.concept.GetConceptsResult;
import org.siemac.metamac.srm.web.shared.concept.GetStatisticalOperationsAction;
import org.siemac.metamac.srm.web.shared.concept.GetStatisticalOperationsResult;
import org.siemac.metamac.srm.web.shared.criteria.CodelistWebCriteria;
import org.siemac.metamac.srm.web.shared.criteria.ConceptWebCriteria;
import org.siemac.metamac.srm.web.shared.criteria.DataStructureDefinitionWebCriteria;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusAction;
import org.siemac.metamac.srm.web.shared.dsd.UpdateDsdsProcStatusResult;
import org.siemac.metamac.srm.web.shared.criteria.StatisticalOperationWebCriteria;
import org.siemac.metamac.srm.web.shared.dsd.CancelDsdValidityAction;
import org.siemac.metamac.srm.web.shared.dsd.CancelDsdValidityResult;
import org.siemac.metamac.srm.web.shared.dsd.DeleteDsdsAction;
import org.siemac.metamac.srm.web.shared.dsd.DeleteDsdsResult;
import org.siemac.metamac.srm.web.shared.dsd.GetDsdsAction;
import org.siemac.metamac.srm.web.shared.dsd.GetDsdsResult;
import org.siemac.metamac.srm.web.shared.dsd.SaveDsdAction;
import org.siemac.metamac.srm.web.shared.dsd.SaveDsdResult;
import org.siemac.metamac.web.common.client.enums.MessageTypeEnum;
import org.siemac.metamac.web.common.client.events.SetTitleEvent;
import org.siemac.metamac.web.common.client.events.ShowMessageEvent;
import org.siemac.metamac.web.common.client.utils.WaitingAsyncCallbackHandlingError;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.siemac.metamac.web.common.shared.exception.MetamacWebExceptionItem;

import com.arte.statistic.sdmx.v2_1.domain.enume.srm.domain.RelatedResourceTypeEnum;
import com.google.gwt.event.shared.GwtEvent.Type;
import com.google.inject.Inject;
import com.google.web.bindery.event.shared.EventBus;
import com.gwtplatform.dispatch.shared.DispatchAsync;
import com.gwtplatform.mvp.client.HasUiHandlers;
import com.gwtplatform.mvp.client.Presenter;
import com.gwtplatform.mvp.client.View;
import com.gwtplatform.mvp.client.annotations.ContentSlot;
import com.gwtplatform.mvp.client.annotations.NameToken;
import com.gwtplatform.mvp.client.annotations.ProxyCodeSplit;
import com.gwtplatform.mvp.client.annotations.TitleFunction;
import com.gwtplatform.mvp.client.annotations.UseGatekeeper;
import com.gwtplatform.mvp.client.proxy.Place;
import com.gwtplatform.mvp.client.proxy.PlaceManager;
import com.gwtplatform.mvp.client.proxy.PlaceRequest;
import com.gwtplatform.mvp.client.proxy.Proxy;
import com.gwtplatform.mvp.client.proxy.RevealContentEvent;
import com.gwtplatform.mvp.client.proxy.RevealContentHandler;
import com.smartgwt.client.widgets.grid.events.HasRecordClickHandlers;
import com.smartgwt.client.widgets.grid.events.RecordClickEvent;
import com.smartgwt.client.widgets.grid.events.RecordClickHandler;

public class DsdListPresenter extends Presenter<DsdListPresenter.DsdListView, DsdListPresenter.DsdListProxy> implements DsdListUiHandlers {

    private final DispatchAsync                       dispatcher;
    private final PlaceManager                        placeManager;

    /**
     * Use this in leaf presenters, inside their {@link #revealInParent} method.
     */
    @ContentSlot
    public static final Type<RevealContentHandler<?>> TYPE_SetContextAreaContentDsdList = new Type<RevealContentHandler<?>>();

    @ProxyCodeSplit
    @NameToken(NameTokens.dsdListPage)
    @UseGatekeeper(LoggedInGatekeeper.class)
    public interface DsdListProxy extends Proxy<DsdListPresenter>, Place {
    }

    @TitleFunction
    public static String getTranslatedTitle() {
        return MetamacSrmWeb.getConstants().breadcrumbDsdList();
    }

    public interface DsdListView extends View, HasUiHandlers<DsdListUiHandlers> {

        public void setDsds(List<DataStructureDefinitionMetamacBasicDto> dataStructureDefinitionDtos, int firstResult, int totalResults);
        HasRecordClickHandlers getSelectedDsd();
        List<String> getSelectedDsdUrns();
        void onNewDsdCreated();

        com.smartgwt.client.widgets.events.HasClickHandlers getDelete();

        void setOperations(GetStatisticalOperationsResult result);

        // Search section
        void setOperationsForSearchSection(GetStatisticalOperationsResult result);
        void setDimensionConceptsForSearchSection(GetConceptsResult result);
        void setAttributeConceptsForSearchSection(GetConceptsResult result);
        void setCodelistsForSearchSection(GetCodelistsResult result);
        void clearSearchSection();
        DataStructureDefinitionWebCriteria getDataStructureDefinitionWebCriteria();
    }

    @Inject
    public DsdListPresenter(EventBus eventBus, DsdListView dsdListView, DsdListProxy dsdListProxy, DispatchAsync dispatcher, PlaceManager placeManager) {
        super(eventBus, dsdListView, dsdListProxy);
        this.dispatcher = dispatcher;
        this.placeManager = placeManager;
        getView().setUiHandlers(this);
    }

    @Override
    protected void revealInParent() {
        RevealContentEvent.fire(this, MainPagePresenter.TYPE_SetContextAreaContent, this);
    }

    @Override
    public void prepareFromRequest(PlaceRequest request) {
        super.prepareFromRequest(request);
        // Load DSDs
        retrieveDsdList(SrmWebConstants.SCHEME_LIST_FIRST_RESULT, SrmWebConstants.SCHEME_LIST_MAX_RESULTS,
                MetamacWebCriteriaClientUtils.addLastVersionConditionToDataStructureDefinitionWebCriteria(new DataStructureDefinitionWebCriteria()));
        // Clear search section
        getView().clearSearchSection();
    }

    @Override
    protected void onBind() {
        super.onBind();

        // Go to selected DSD
        registerHandler(getView().getSelectedDsd().addRecordClickHandler(new RecordClickHandler() {

            @Override
            public void onRecordClick(RecordClickEvent event) {
                if (event.getFieldNum() != 0) {
                    DsdRecord record = (DsdRecord) event.getRecord();
                    goToDsd(record.getUrn());
                }
            }
        }));

        // Delete DSD
        registerHandler(getView().getDelete().addClickHandler(new com.smartgwt.client.widgets.events.ClickHandler() {

            @Override
            public void onClick(com.smartgwt.client.widgets.events.ClickEvent event) {
                List<String> dsdsToDelete = getView().getSelectedDsdUrns();
                deleteDsds(dsdsToDelete);
            }
        }));

    }

    @Override
    protected void onReveal() {
        super.onReveal();
        SetTitleEvent.fire(this, getConstants().dsds());
        SelectMenuButtonEvent.fire(DsdListPresenter.this, ToolStripButtonEnum.DSD_LIST);
    }

    @Override
    protected void onHide() {
        super.onHide();
    }

    @Override
    public void saveDsd(DataStructureDefinitionMetamacDto dataStructureDefinitionMetamacDto) {
        dispatcher.execute(new SaveDsdAction(dataStructureDefinitionMetamacDto), new WaitingAsyncCallbackHandlingError<SaveDsdResult>(this) {

            @Override
            public void onWaitSuccess(SaveDsdResult result) {
                retrieveDsdList(SrmWebConstants.SCHEME_LIST_FIRST_RESULT, SrmWebConstants.SCHEME_LIST_MAX_RESULTS,
                        MetamacWebCriteriaClientUtils.addLastVersionConditionToDataStructureDefinitionWebCriteria(getView().getDataStructureDefinitionWebCriteria()));
                fireSuccessMessage(MetamacSrmWeb.getMessages().dsdSaved());
            }
        });
    }

    @Override
    public void deleteDsds(List<String> urns) {
        dispatcher.execute(new DeleteDsdsAction(urns), new WaitingAsyncCallbackHandlingError<DeleteDsdsResult>(this) {

            @Override
            public void onWaitSuccess(DeleteDsdsResult result) {
                fireSuccessMessage(MetamacSrmWeb.getMessages().dsdDeleted());
            }

            @Override
            protected void afterResult() {
                retrieveDsdList(SrmWebConstants.SCHEME_LIST_FIRST_RESULT, SrmWebConstants.SCHEME_LIST_MAX_RESULTS,
                        MetamacWebCriteriaClientUtils.addLastVersionConditionToDataStructureDefinitionWebCriteria(getView().getDataStructureDefinitionWebCriteria()));
            }

        });
    }
    /**
     * AsyncCallback to fetch DSDs
     */
    @Override
    public void retrieveDsdList(int firstResult, int maxResults, DataStructureDefinitionWebCriteria dataStructureDefinitionWebCriteria) {
        dispatcher.execute(new GetDsdsAction(firstResult, maxResults, dataStructureDefinitionWebCriteria), new WaitingAsyncCallbackHandlingError<GetDsdsResult>(this) {

            @Override
            public void onWaitSuccess(GetDsdsResult result) {
                getView().setDsds(result.getDsdDtos(), result.getFirstResultOut(), result.getTotalResults());
            }
        });
    }

    @Override
    public void exportDsds(List<String> urns, ExportDetailEnum detail, ExportReferencesEnum references) {

        dispatcher.execute(new ExportSDMXResourceAction(urns, RelatedResourceTypeEnum.DATA_STRUCTURE, detail, references), new WaitingAsyncCallbackHandlingExportResult(this, dispatcher));
    }

    @Override
    public void cancelValidity(List<String> urns) {
        dispatcher.execute(new CancelDsdValidityAction(urns), new WaitingAsyncCallbackHandlingError<CancelDsdValidityResult>(this) {

            @Override
            public void onWaitSuccess(CancelDsdValidityResult result) {
                fireSuccessMessage(getMessages().dsdCanceledValidity());
            }

            @Override
            protected void afterResult() {
                retrieveDsdList(SrmWebConstants.SCHEME_LIST_FIRST_RESULT, SrmWebConstants.SCHEME_LIST_MAX_RESULTS,
                        MetamacWebCriteriaClientUtils.addLastVersionConditionToDataStructureDefinitionWebCriteria(getView().getDataStructureDefinitionWebCriteria()));
            }
        });
    }

    @Override
    public void updateDsdsProcStatus(final List<String> urns, ProcStatusEnum nextProcStatus, final DsdBulkSelection selection) {
        dispatcher.execute(new UpdateDsdsProcStatusAction(urns, nextProcStatus), new WaitingAsyncCallbackHandlingError<UpdateDsdsProcStatusResult>(this) {

            @Override
            public void onWaitSuccess(UpdateDsdsProcStatusResult result) {
                fireBulkProcStatusMessage(urns.size(), result, selection);
            }

            @Override
            protected void afterResult() {
                retrieveDsdList(SrmWebConstants.SCHEME_LIST_FIRST_RESULT, SrmWebConstants.SCHEME_LIST_MAX_RESULTS,
                        MetamacWebCriteriaClientUtils.addLastVersionConditionToDataStructureDefinitionWebCriteria(getView().getDataStructureDefinitionWebCriteria()));
            }
        });
    }

    /**
     * Reports what happened with the whole request, closing the count against what the user had selected.
     * <p>
     * Only one panel can be shown at a time, so the outcome decides its severity: green when everything went through, amber when something is worth reading and red when nothing could be updated. Any
     * exclusion degrades the panel to amber on purpose: green hides itself after a few seconds and the warning about the excluded resources would go unnoticed.
     * </p>
     *
     * @param requestedCount DSDs actually sent to the server, which excludes the ones left out on the client
     */
    private void fireBulkProcStatusMessage(int requestedCount, UpdateDsdsProcStatusResult result, DsdBulkSelection selection) {

        int updatedCount = result.getUpdatedUrns() == null ? 0 : result.getUpdatedUrns().size();
        String exclusionsText = buildExclusionsText(selection);

        // Both trees travel in the same panel: a partial run carries failures of its own and, at the same time, warnings about the ones that did go through
        MetamacWebException reportedException = mergeExceptions(result.getFailuresException(), result.getNotificationException());

        if (updatedCount == 0 && requestedCount > 0) {
            String message = getConstants().dsdsBulkNoneUpdated() + exclusionsText;
            DsdListPresenter.this.fireEvent(new ShowMessageEvent(message, reportedException, MessageTypeEnum.ERROR));
            return;
        }

        boolean partial = updatedCount < requestedCount;
        String message = partial
                ? getMessages().dsdsBulkUpdatedPartially(String.valueOf(updatedCount), String.valueOf(requestedCount))
                : getMessages().dsdsBulkUpdated(String.valueOf(updatedCount));
        message = message + exclusionsText;

        // A partial run is always worth reading, even in the unlikely case that nothing came back to hang below the message
        if (partial || reportedException != null || selection.hasExclusions()) {
            ShowMessageEvent.fireWarningMessageWithError(DsdListPresenter.this, message, reportedException);
        } else {
            ShowMessageEvent.fireSuccessMessage(DsdListPresenter.this, message);
        }
    }

    /**
     * Joins the two trees the server reports into the single one the panel can show, without touching either of them: what failed and what went through but is worth warning about are told apart by
     * their own wording, not by arriving in separate messages.
     */
    private MetamacWebException mergeExceptions(MetamacWebException failuresException, MetamacWebException notificationException) {
        if (failuresException == null) {
            return notificationException;
        }
        if (notificationException == null) {
            return failuresException;
        }
        List<MetamacWebExceptionItem> items = new ArrayList<MetamacWebExceptionItem>();
        items.addAll(failuresException.getWebExceptionItems());
        items.addAll(notificationException.getWebExceptionItems());
        return new MetamacWebException(items);
    }

    /**
     * The excluded DSDs never reached the server, so their count comes from the client and is appended to the report in every scenario where there is one.
     */
    private String buildExclusionsText(DsdBulkSelection selection) {
        StringBuilder text = new StringBuilder();
        int temporalVersionCount = selection.getExcludedCount(DsdBulkExclusionReasonEnum.TEMPORAL_VERSION);
        if (temporalVersionCount > 0) {
            text.append(" ").append(getMessages().dsdsBulkExcludedTemporalVersion(String.valueOf(temporalVersionCount)));
        }
        int nonDefaultMaintainerCount = selection.getExcludedCount(DsdBulkExclusionReasonEnum.NON_DEFAULT_MAINTAINER);
        if (nonDefaultMaintainerCount > 0) {
            text.append(" ").append(getMessages().dsdsBulkExcludedNonDefaultMaintainer(String.valueOf(nonDefaultMaintainerCount)));
        }
        return text.toString();
    }

    @Override
    public void retrieveStatisticalOperations(int firstResult, int maxResults, String criteria) {
        StatisticalOperationWebCriteria statisticalOperationWebCriteria = new StatisticalOperationWebCriteria(criteria);
        dispatcher.execute(new GetStatisticalOperationsAction(firstResult, maxResults, statisticalOperationWebCriteria), new WaitingAsyncCallbackHandlingError<GetStatisticalOperationsResult>(this) {

            @Override
            public void onWaitSuccess(GetStatisticalOperationsResult result) {
                getView().setOperations(result);
            }
        });
    }

    //
    // SEARCH SECTION CRITERIA
    //

    @Override
    public void retrieveStatisticalOperationsForSearchSection(int firstResult, int maxResults, String criteria) {

        StatisticalOperationWebCriteria statisticalOperationWebCriteria = new StatisticalOperationWebCriteria(criteria);
        statisticalOperationWebCriteria.setNoFilterByUserPrincipal(true);

        dispatcher.execute(new GetStatisticalOperationsAction(firstResult, maxResults, statisticalOperationWebCriteria), new WaitingAsyncCallbackHandlingError<GetStatisticalOperationsResult>(this) {

            @Override
            public void onWaitSuccess(GetStatisticalOperationsResult result) {
                getView().setOperationsForSearchSection(result);
            }
        });
    }

    @Override
    public void retrieveDimensionConceptsForSearchSection(int firstResult, int maxResults, String criteria) {
        ConceptWebCriteria conceptWebCriteria = new ConceptWebCriteria(criteria);

        // Only last version to avoid duplicate entries in the popup after version is stripped from URNs.
        // deduplicateIgnoringVersion is required because the isLastVersion OR filter can match multiple
        conceptWebCriteria.setIsLastVersion(Boolean.TRUE);
        conceptWebCriteria.setDeduplicateIgnoringVersion(true);

        dispatcher.execute(new GetConceptsAction(firstResult, maxResults, conceptWebCriteria), new WaitingAsyncCallbackHandlingError<GetConceptsResult>(this) {

            @Override
            public void onWaitSuccess(GetConceptsResult result) {
                getView().setDimensionConceptsForSearchSection(result);
            }
        });
    }

    @Override
    public void retrieveAttributeConceptsForSearchSection(int firstResult, int maxResults, String criteria) {
        ConceptWebCriteria conceptWebCriteria = new ConceptWebCriteria(criteria);
        // See retrieveDimensionConceptsForSearchSection for explanation
        conceptWebCriteria.setIsLastVersion(Boolean.TRUE);
        conceptWebCriteria.setDeduplicateIgnoringVersion(true);
        dispatcher.execute(new GetConceptsAction(firstResult, maxResults, conceptWebCriteria), new WaitingAsyncCallbackHandlingError<GetConceptsResult>(this) {

            @Override
            public void onWaitSuccess(GetConceptsResult result) {
                getView().setAttributeConceptsForSearchSection(result);
            }
        });
    }

    @Override
    public void retrieveCodelistForSearchSection(int firstResult, int maxResults, String criteria) {

        CodelistWebCriteria codelistWebCriteria = new CodelistWebCriteria(criteria);

        codelistWebCriteria.setIsLastVersion(Boolean.TRUE);
        codelistWebCriteria.setDeduplicateIgnoringVersion(true);

        dispatcher.execute(new GetCodelistsAction(firstResult, maxResults, codelistWebCriteria), new WaitingAsyncCallbackHandlingError<GetCodelistsResult>(this) {

            @Override
            public void onWaitFailure(Throwable caught) {
                ShowMessageEvent.fireErrorMessage(DsdListPresenter.this, caught);
            }

            @Override
            public void onWaitSuccess(GetCodelistsResult result) {
                getView().setCodelistsForSearchSection(result);
            }
        });
    }

    //
    // NAVIGATION
    //

    @Override
    public void goTo(List<PlaceRequest> location) {
        if (location != null && !location.isEmpty()) {
            placeManager.revealPlaceHierarchy(location);
        }
    }

    @Override
    public void goToDsd(String urn) {
        if (!StringUtils.isBlank(urn)) {
            placeManager.revealRelativePlace(PlaceRequestUtils.buildRelativeDsdPlaceRequest(urn));
        }
    }
}
