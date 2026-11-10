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

// A button is shown only when every selected record allows the action individually, not when every record is in the same state
// (e.g. sending to production validation is legal both from DRAFT and from VALIDATION_REJECTED)
public abstract class LifeCycleBaseListViewImpl<C extends UiHandlers> extends ViewWithUiHandlers<C> {

    private final List<ToolStripButton> selectionDependentButtons = new ArrayList<ToolStripButton>();

    // Replaces the lambda this code cannot use (Java 7)
    public interface RecordPredicate {

        boolean matches(ListGridRecord record);
    }

    protected void registerSelectionDependentButton(ToolStripButton button) {
        button.setVisible(false);
        selectionDependentButtons.add(button);
    }

    // Must run from the methods that repopulate the grid too: setData() destroys the selection without firing a selection changed event, so the buttons would stay visible with nothing selected
    protected void hideSelectionDependentButtons() {
        for (ToolStripButton button : selectionDependentButtons) {
            button.hide();
        }
    }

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

    // records is never empty; implementations normally delegate to showButtonIfAllRecordsMatch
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
