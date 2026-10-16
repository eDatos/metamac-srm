package org.siemac.metamac.srm.web.client.view;

import java.util.ArrayList;
import java.util.List;

import org.siemac.metamac.srm.web.client.model.record.VersionableResourceRecord;

import com.gwtplatform.mvp.client.UiHandlers;
import com.gwtplatform.mvp.client.ViewWithUiHandlers;
import com.smartgwt.client.widgets.grid.ListGrid;
import com.smartgwt.client.widgets.grid.ListGridRecord;
import com.smartgwt.client.widgets.grid.events.SelectionChangedHandler;
import com.smartgwt.client.widgets.grid.events.SelectionEvent;
import com.smartgwt.client.widgets.toolbar.ToolStripButton;

/**
 * Toolbar behaviour shared by the listings of the five life cycle resources: which buttons depend on the selection, when they are shown and how the selected URNs are collected.
 * <p>
 * It covers the toolbar only, not the layout: every view keeps its own search section and its own grid.
 * </p>
 * <p>
 * The rule for every selection-dependent button is the same: it is shown only when <b>every</b> selected record allows the action. Note that is not the same as requiring every record to be in the
 * same state — sending to production validation is legal both from DRAFT and from VALIDATION_REJECTED.
 * </p>
 *
 * @param <C> UiHandlers of the view
 */
public abstract class LifeCycleBaseListViewImpl<C extends UiHandlers> extends ViewWithUiHandlers<C> {

    private final List<ToolStripButton> selectionDependentButtons = new ArrayList<ToolStripButton>();

    /**
     * Condition a record must satisfy. Replaces the lambda this code cannot use.
     */
    public interface RecordPredicate {

        boolean matches(ListGridRecord record);
    }

    /**
     * Declares a button as selection dependent and hides it, which is the state every one of them starts in.
     */
    protected void registerSelectionDependentButton(ToolStripButton button) {
        button.setVisible(false);
        selectionDependentButtons.add(button);
    }

    /**
     * Hides every selection-dependent button.
     * <p>
     * Must be called from the methods that repopulate the grid as well, not only when the selection is cleared by the user: {@code setData()} destroys the selection without firing a selection
     * changed event, so the buttons would stay visible while nothing is selected any more.
     * </p>
     */
    protected void hideSelectionDependentButtons() {
        for (ToolStripButton button : selectionDependentButtons) {
            button.hide();
        }
    }

    /**
     * Handler that keeps the toolbar in sync with the selection, so that no view has to write it again.
     */
    protected SelectionChangedHandler createSelectionChangedHandler(final ListGrid listGrid) {
        return new SelectionChangedHandler() {

            @Override
            public void onSelectionChanged(SelectionEvent event) {
                ListGridRecord[] records = listGrid.getSelectedRecords();
                if (records != null && records.length > 0) {
                    updateSelectionDependentButtonsVisibility(records);
                } else {
                    hideSelectionDependentButtons();
                }
            }
        };
    }

    /**
     * Decides which selection-dependent buttons to show for the current selection, normally through {@link #showButtonIfAllRecordsMatch}.
     *
     * @param records selected records, never empty
     */
    protected abstract void updateSelectionDependentButtonsVisibility(ListGridRecord[] records);

    protected void showButtonIfAllRecordsMatch(ToolStripButton button, ListGridRecord[] records, RecordPredicate predicate) {
        if (allRecordsMatch(records, predicate)) {
            button.show();
        } else {
            button.hide();
        }
    }

    protected boolean allRecordsMatch(ListGridRecord[] records, RecordPredicate predicate) {
        if (records == null || records.length == 0) {
            return false;
        }
        for (int i = 0; i < records.length; i++) {
            if (!predicate.matches(records[i])) {
                return false;
            }
        }
        return true;
    }

    protected List<String> getSelectedUrns(ListGrid listGrid) {
        List<String> urns = new ArrayList<String>();
        ListGridRecord[] records = listGrid.getSelectedRecords();
        if (records != null) {
            for (int i = 0; i < records.length; i++) {
                urns.add(((VersionableResourceRecord) records[i]).getUrn());
            }
        }
        return urns;
    }
}
