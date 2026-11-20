package org.siemac.metamac.srm.web.client;

import org.siemac.metamac.web.common.client.utils.I18nMessagesBundle;

import com.google.gwt.core.client.GWT;
import com.google.gwt.resources.client.ClientBundle;
import com.google.gwt.resources.client.TextResource;

public interface SrmEnumBundle extends ClientBundle, I18nMessagesBundle {

    SrmEnumBundle ENUM_BUNDLE = GWT.create(SrmEnumBundle.class);

    @Source("SrmWebCoreMessages_es.properties")
    TextResource messagesEs();

    @Source("SrmWebCoreMessages_en.properties")
    TextResource messagesEn();

    @Source("SrmWebCoreMessages_ca.properties")
    TextResource messagesCa();

    @Source("SrmWebCoreMessages_pt.properties")
    TextResource messagesPt();
}
