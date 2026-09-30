package org.siemac.metamac.srm.web.code.widgets;

import static org.siemac.metamac.srm.web.client.MetamacSrmWeb.getConstants;

import org.siemac.metamac.srm.web.shared.code.enums.VariableElementShapeTypeEnum;
import org.siemac.metamac.web.common.client.widgets.form.fields.I18nSelectItem;
import org.siemac.metamac.srm.web.client.utils.SrmEnumMessages;
import org.siemac.metamac.srm.core.code.dto.VariableDto;
import org.siemac.metamac.srm.web.client.MetamacSrmWeb;
import org.siemac.metamac.srm.web.code.utils.CommonUtils;
import org.siemac.metamac.srm.web.code.view.handlers.VariableUiHandlers;
import org.siemac.metamac.srm.web.shared.ImportableResourceTypeEnum;
import org.siemac.metamac.srm.web.shared.utils.SrmSharedTokens;
import org.siemac.metamac.web.common.client.widgets.ImportResourceWindow;
import org.siemac.metamac.web.common.client.widgets.InformationLabel;

import com.smartgwt.client.widgets.form.fields.HiddenItem;

public class ImportVariableElementShapeWindow extends ImportResourceWindow {

    private VariableUiHandlers uiHandlers;
    
    public ImportVariableElementShapeWindow() {
        super(getConstants().actionImportVariableElementShape());

        InformationLabel informationLabel = new InformationLabel(getConstants().variableElementShapeUploadFileTypeInfoMessage());
        informationLabel.setWidth(300);
        informationLabel.setMargin(10);
        body.addMember(informationLabel);

        UploadShapeForm form = new UploadShapeForm();
        setForm(form);
    }

    public void setVariable(VariableDto variableDto) {
        ((HiddenItem) form.getItem(SrmSharedTokens.UPLOAD_PARAM_VARIABLE_URN)).setDefaultValue(variableDto.getUrn());
    }

    private class UploadShapeForm extends UploadForm {

        public UploadShapeForm() {
            super(getConstants().variableElementShape());

            I18nSelectItem shapeType = new I18nSelectItem(SrmSharedTokens.UPLOAD_PARAM_VARIABLE_ELEMENT_SHAPE_TYPE, getConstants().variableElementShapeType(), VariableElementShapeTypeEnum.values(), SrmEnumMessages.VARIABLE_ELEMENT_SHAPE_TYPE_ENUM_PREFIX);
            shapeType.setRequired(true);
            shapeType.setAllowEmptyValue(true);
            shapeType.setWidth(100);

            HiddenItem fileTypeItem = new HiddenItem(SrmSharedTokens.UPLOAD_PARAM_FILE_TYPE);
            fileTypeItem.setDefaultValue(ImportableResourceTypeEnum.VARIABLE_ELEMENT_SHAPE.name());

            HiddenItem variableUrnItem = new HiddenItem(SrmSharedTokens.UPLOAD_PARAM_VARIABLE_URN);

            addFieldsInThePenultimePosition(shapeType, fileTypeItem, variableUrnItem);
        }
    }

    @Override
    public String getRelativeURL(String url) {
        return MetamacSrmWeb.getRelativeURL(url);
    }
    
    @Override
    public void showWaitPopup() {
        getUiHandlers().showWaitPopup();
    }

    public void setUiHandlers(VariableUiHandlers uiHandlers) {
        this.uiHandlers = uiHandlers;
    }

    public VariableUiHandlers getUiHandlers() {
        return uiHandlers;
    }
}
