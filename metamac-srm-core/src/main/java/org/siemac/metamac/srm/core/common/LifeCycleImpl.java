package org.siemac.metamac.srm.core.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang.ArrayUtils;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.joda.time.DateTime;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionBuilder;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.core.common.exception.MetamacExceptionItemBuilder;
import org.siemac.metamac.core.common.exception.utils.ExceptionUtils;
import org.siemac.metamac.srm.core.base.domain.SrmLifeCycleMetadata;
import org.siemac.metamac.srm.core.category.serviceapi.CategoriesMetamacService;
import org.siemac.metamac.srm.core.code.invocation.service.NoticesRestInternalService;
import org.siemac.metamac.srm.core.common.error.ServiceExceptionParameters;
import org.siemac.metamac.srm.core.common.error.ServiceExceptionType;
import org.siemac.metamac.srm.core.common.service.utils.SrmServiceUtils;
import org.siemac.metamac.srm.core.common.service.utils.shared.ProcStatusForActionsUtils;
import org.siemac.metamac.srm.core.conf.SrmConfiguration;
import org.siemac.metamac.srm.core.dsd.domain.DataStructureDefinitionVersionMetamac;
import org.siemac.metamac.srm.core.dsd.serviceapi.DataStructureDefinitionMetamacService;
import org.siemac.metamac.srm.core.dsd.serviceimpl.DsdStreamMessagingCallbackImpl;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.organisation.domain.OrganisationSchemeVersionMetamac;
import org.siemac.metamac.srm.core.organisation.serviceapi.OrganisationsMetamacService;
import org.siemac.metamac.srm.core.serviceapi.StreamMessagingService;
import org.siemac.metamac.srm.core.serviceimpl.result.ResourceVersionPublicationResult;
import org.siemac.metamac.srm.core.serviceimpl.result.SendStreamMessageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallbackWithoutResult;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.arte.statistic.sdmx.srm.core.base.domain.ItemSchemeVersion;
import com.arte.statistic.sdmx.srm.core.base.domain.MaintainableArtefact;
import com.arte.statistic.sdmx.srm.core.base.serviceimpl.utils.ValidationUtils;
import com.arte.statistic.sdmx.srm.core.category.domain.Categorisation;
import com.arte.statistic.sdmx.srm.core.common.service.utils.SdmxSrmUtils;
import com.arte.statistic.sdmx.srm.core.common.service.utils.SdmxSrmValidationUtils;
import com.arte.statistic.sdmx.srm.core.constants.SdmxConstants;
import com.arte.statistic.sdmx.srm.core.organisation.domain.Organisation;

public abstract class LifeCycleImpl implements LifeCycle {

    private static final Logger                   LOG                                    = LoggerFactory.getLogger(LifeCycleImpl.class);

    // Source states of every transition. The table lives in ProcStatusForActionsUtils so that the GWT client decides which buttons to show using the very same definition.
    protected static final ProcStatusEnum[]       procStatusToSendToProductionValidation = ProcStatusForActionsUtils.getProcStatusToSendToProductionValidation();
    protected static final ProcStatusEnum[]       procStatusToSendToDiffusionValidation  = ProcStatusForActionsUtils.getProcStatusToSendToDiffusionValidation();
    protected static final ProcStatusEnum[]       procStatusToRejectProductionValidation = ProcStatusForActionsUtils.getProcStatusToRejectProductionValidation();
    protected static final ProcStatusEnum[]       procStatusToRejectDiffusionValidation  = ProcStatusForActionsUtils.getProcStatusToRejectDiffusionValidation();
    protected static final ProcStatusEnum[]       procStatusToPublishInternally          = ProcStatusForActionsUtils.getProcStatusToPublishInternally();
    protected static final ProcStatusEnum[]       procStatusToPublishExternally          = ProcStatusForActionsUtils.getProcStatusToPublishExternally();

    // Due to java restrictions, this must be inialized out of constructor of LifeCycle
    protected LifeCycleCallback                   callback                               = null;

    @Autowired
    private OrganisationsMetamacService           organisationsService;

    @Autowired
    private CategoriesMetamacService              categoriesService;

    @Autowired
    private SrmConfiguration                      srmConfiguration;

    @Autowired
    private DataStructureDefinitionMetamacService dataStructureDefinitionMetamacService;

    @Autowired
    private StreamMessagingService                streamMessagingService;

    @Autowired
    private DsdStreamMessagingCallbackImpl        dsdStreamMessagingCallback;

    @Autowired
    private NoticesRestInternalService            noticesRestInternalService;

    @Autowired
    private PlatformTransactionManager            transactionManager;

    public LifeCycleImpl() {
    }

    @Override
    public Object sendToProductionValidation(ServiceContext ctx, String urn) throws MetamacException {

        // Validation
        checkInvocation(urn);

        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToSendToProductionValidation);
        ProcStatusEnum targetStatus = ProcStatusEnum.PRODUCTION_VALIDATION;

        // Previous update actions
        callback.executeBeforeSendProductionValidation(ctx, srmResourceVersion);

        // Validate to send to production
        checkResourceInProductionValidation(ctx, urn, srmResourceVersion, targetStatus);

        // Update life cycle metadata
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        lifeCycle.setProcStatus(targetStatus);
        lifeCycle.setProductionValidationDate(new DateTime());
        lifeCycle.setProductionValidationUser(ctx.getUserId());
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);

        return srmResourceVersion;
    }

    @Override
    public Object sendToDiffusionValidation(ServiceContext ctx, String urn) throws MetamacException {

        // Validation
        checkInvocation(urn);

        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToSendToDiffusionValidation);

        ProcStatusEnum targetStatus = ProcStatusEnum.DIFFUSION_VALIDATION;

        // Validate to send to Diffusion
        checkResourceInDiffusionValidation(ctx, urn, srmResourceVersion, targetStatus);

        // Update life cycle metadata
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        lifeCycle.setProcStatus(targetStatus);
        lifeCycle.setDiffusionValidationDate(new DateTime());
        lifeCycle.setDiffusionValidationUser(ctx.getUserId());
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);

        return srmResourceVersion;
    }

    @Override
    public Object rejectProductionValidation(ServiceContext ctx, String urn) throws MetamacException {

        // Validation
        checkInvocation(urn);

        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToRejectProductionValidation);

        ProcStatusEnum targetStatus = ProcStatusEnum.VALIDATION_REJECTED;

        // Validate to reject
        checkResourceInRejectProductionValidation(urn, srmResourceVersion, targetStatus);

        // Update life cycle metadata
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        lifeCycle.setProcStatus(targetStatus);
        lifeCycle.setProductionValidationDate(null);
        lifeCycle.setProductionValidationUser(null);
        lifeCycle.setDiffusionValidationDate(null);
        lifeCycle.setDiffusionValidationUser(null);
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);

        return srmResourceVersion;
    }

    @Override
    public Object rejectDiffusionValidation(ServiceContext ctx, String urn) throws MetamacException {

        // Validation
        checkInvocation(urn);

        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToRejectDiffusionValidation);

        ProcStatusEnum targetStatus = ProcStatusEnum.VALIDATION_REJECTED;

        // Validate to reject
        checkResourceInRejectDiffusionValidation(urn, srmResourceVersion, targetStatus);

        // Update life cycle metadata
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        lifeCycle.setProcStatus(targetStatus);
        lifeCycle.setProductionValidationDate(null);
        lifeCycle.setProductionValidationUser(null);
        lifeCycle.setDiffusionValidationDate(null);
        lifeCycle.setDiffusionValidationUser(null);
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);

        return srmResourceVersion;
    }

    @Override
    public ResourceVersionPublicationResult<?> publishInternally(ServiceContext ctx, String urn, Boolean forceLastestFinal) throws MetamacException {
        // Validation
        checkInvocation(urn);

        ProcStatusEnum targetStatus = ProcStatusEnum.INTERNALLY_PUBLISHED;
        Object srmResourceVersion = prePublishResourceInInternallyPublished(ctx, urn, targetStatus);

        // Merge temporal version if is needed
        srmResourceVersion = callback.mergeTemporal(ctx, srmResourceVersion);

        // Update life cycle metadata
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        boolean isTemporalVersionWithExternalPublished = false;
        if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(lifeCycle.getProcStatus())) {
            isTemporalVersionWithExternalPublished = true;
        }
        lifeCycle.setProcStatus(targetStatus);
        lifeCycle.setInternalPublicationDate(new DateTime());
        lifeCycle.setInternalPublicationUser(ctx.getUserId());
        MaintainableArtefact maintainableArtefact = callback.getMaintainableArtefact(srmResourceVersion);
        maintainableArtefact.setFinalLogicClient(Boolean.TRUE);
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);
        srmResourceVersion = callback.publishInternallyConcreteResource(ctx, srmResourceVersion);
        srmResourceVersion = callback.markSrmResourceAsFinal(ctx, srmResourceVersion, forceLastestFinal);

        // Mark categorisations as final
        if (callback.canHaveCategorisations()) {
            List<Categorisation> categorisations = categoriesService.retrieveCategorisationsByArtefact(ctx, urn);
            for (Categorisation categorisation : categorisations) {
                categoriesService.markCategorisationAsFinal(ctx, categorisation.getMaintainableArtefact().getUrn());
            }
        }

        SendStreamMessageResult sendStreamMessageResult;
        // If the artefact to publishInternally is a temporal version (a merge was performed) and if the Proc Status of original version is PublishExternally, then merge changes to publish externally
        // version
        // if (callback.isTemporalToPublishExternally(ctx, srmResourceVersion)) {
        if (isTemporalVersionWithExternalPublished) {
            sendStreamMessageResult = publishExternally(ctx, maintainableArtefact.getUrn());
        } else {
            sendStreamMessageResult = callback.notifyPublicationAfterCommit(srmResourceVersion);
        }
        // Looking for the DSDs that use this resource only makes sense when the resource can actually be used by one. For the rest it is a search that cannot match anything, and it is not cheap:
        // it walks the whole graph of every candidate DSD.
        if (callback.canBeUsedAsDsdComponentRepresentation()) {
            scheduleAssociatedDsdsNotification(ctx, srmResourceVersion);
        }

        return new ResourceVersionPublicationResult<>(sendStreamMessageResult.getContent(), sendStreamMessageResult.getExceptions(), srmResourceVersion);
    }

    @Override
    public Object prePublishResourceInInternallyPublished(ServiceContext ctx, String urn, ProcStatusEnum targetStatus) throws MetamacException {
        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToPublishInternally);

        // Validate to publish internally
        checkResourceInInternallyPublished(ctx, urn, srmResourceVersion, targetStatus);

        return srmResourceVersion;
    }

    @Override
    public ResourceVersionPublicationResult<?> publishExternally(ServiceContext ctx, String urn) throws MetamacException {

        // Validation
        checkInvocation(urn);

        // Retrieve version in specific proc status
        Object srmResourceVersion = callback.retrieveSrmResourceByProcStatus(urn, procStatusToPublishExternally);

        ProcStatusEnum targetStatus = ProcStatusEnum.EXTERNALLY_PUBLISHED;

        // Validate to publish externally
        checkResourceInExternallyPublished(ctx, urn, srmResourceVersion, targetStatus);

        // Start validity and mark as public. Note: if imported or dummy, validFrom can not be override
        if (!callback.getMaintainableArtefact(srmResourceVersion).getIsImported() && callback.getMaintainableArtefact(srmResourceVersion).getValidFrom() == null) {
            srmResourceVersion = callback.startSrmResourceValidity(ctx, srmResourceVersion);
        }
        srmResourceVersion = callback.markSrmResourceAsPublic(ctx, srmResourceVersion);
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);

        // Fill validTo in previous externally published versions without end validity. Note: is imported, validTo can not be override
        if (!callback.getMaintainableArtefact(srmResourceVersion).getIsImported()) {
            List<Object> versionsExternallyPublished = callback.findSrmResourceVersionsWithLowerVersionInProcStatus(ctx, srmResourceVersion, ProcStatusEnum.EXTERNALLY_PUBLISHED);
            for (Object versionExternallyPublished : versionsExternallyPublished) {
                MaintainableArtefact maintainableArtefact = callback.getMaintainableArtefact(versionExternallyPublished);
                if (maintainableArtefact.getValidTo() == null) {
                    callback.endSrmResourceValidity(ctx, versionExternallyPublished);
                }
            }
        }

        // Update life cycle metadata to publish externally
        lifeCycle.setProcStatus(targetStatus);
        DateTime externalPublicationDate = callback.getMaintainableArtefact(srmResourceVersion).getValidFrom();
        if (externalPublicationDate == null) {
            externalPublicationDate = new DateTime();
        }
        lifeCycle.setExternalPublicationDate(externalPublicationDate);
        lifeCycle.setExternalPublicationUser(ctx.getUserId());
        srmResourceVersion = callback.updateSrmResource(ctx, srmResourceVersion);

        // Start validity of categorisations and mark as public
        if (callback.canHaveCategorisations()) {
            List<Categorisation> categorisations = categoriesService.retrieveCategorisationsByArtefact(ctx, urn);
            for (Categorisation categorisation : categorisations) {
                categoriesService.startCategorisationValidity(ctx, categorisation.getMaintainableArtefact().getUrn(), null);
                categoriesService.markCategorisationAsPublic(ctx, categorisation.getMaintainableArtefact().getUrn());
            }
        }

        SendStreamMessageResult sendStreamMessageResult = callback.notifyPublicationAfterCommit(srmResourceVersion);
        return new ResourceVersionPublicationResult<>(sendStreamMessageResult.getContent(), sendStreamMessageResult.getExceptions(), srmResourceVersion);
    }

    protected void addOrUpdateExceptionItemByResourceUrnWhenExceptionsNonZero(Map<String, MetamacExceptionItem> exceptionsByResourceUrn, String resourceUrn,
            List<MetamacExceptionItem> exceptionItems) {
        if (CollectionUtils.isEmpty(exceptionItems)) {
            return;
        }
        MetamacExceptionItem exceptionItem = null;
        if (exceptionsByResourceUrn.containsKey(resourceUrn)) {
            exceptionItem = exceptionsByResourceUrn.get(resourceUrn);
        } else {
            exceptionItem = MetamacExceptionItemBuilder.metamacExceptionItem().withCommonServiceExceptionType(ServiceExceptionType.RESOURCE_WITH_INCORRECT_METADATA).withMessageParameters(resourceUrn)
                    .withExceptionItems(new ArrayList<MetamacExceptionItem>()).build();
            exceptionsByResourceUrn.put(resourceUrn, exceptionItem);
        }
        exceptionItem.getExceptionItems().addAll(exceptionItems);
    }

    protected String getLanguageDefault() throws MetamacException {
        return srmConfiguration.retrieveLanguageDefault();
    }

    protected void throwExceptionsInExceptionsMap(Map<String, MetamacExceptionItem> exceptionByResourceUrn, String principalArtefactUrn) throws MetamacException {
        if (exceptionByResourceUrn == null || exceptionByResourceUrn.isEmpty()) {
            return;
        }

        List<MetamacExceptionItem> exceptions = new ArrayList<MetamacExceptionItem>(exceptionByResourceUrn.size());
        // Firstly add exception in principal artefact
        if (principalArtefactUrn != null && exceptionByResourceUrn.containsKey(principalArtefactUrn)) {
            exceptions.add(exceptionByResourceUrn.get(principalArtefactUrn));
            exceptionByResourceUrn.remove(principalArtefactUrn);
        }
        // Add other exceptions
        exceptions.addAll(exceptionByResourceUrn.values());

        ExceptionUtils.throwIfException(exceptions);
    }

    /**
     * Makes validations to sent to production validation. Also revalidates conditions that were checked to go previous statuses
     */
    private void checkResourceInProductionValidation(ServiceContext ctx, String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is production validation
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToSendToProductionValidation);
        }
        // There is not pending tasks
        Boolean isJobInvocation = (Boolean) ((ctx.getProperty(SdmxConstants.SERVICE_CONTEXT_PROP_IS_JOB_INVOCATION) != null)
                ? ctx.getProperty(SdmxConstants.SERVICE_CONTEXT_PROP_IS_JOB_INVOCATION)
                : Boolean.FALSE);
        if (srmResourceVersion instanceof ItemSchemeVersion && !isJobInvocation) {
            SdmxSrmValidationUtils.checkArtefactWithoutTaskInBackground((ItemSchemeVersion) srmResourceVersion);
        }
        // Conditions for concrete resource
        callback.checkConcreteResourceInProductionValidation(ctx, srmResourceVersion, targetStatus);
    }

    /**
     * Makes validations to send to diffusion validation. Also revalidates conditions that were checked to go previous statuses.
     */
    private void checkResourceInDiffusionValidation(ServiceContext ctx, String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is diffusion validation
        if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToSendToDiffusionValidation);
        }

        // Check other conditions
        checkResourceInProductionValidation(ctx, urn, srmResourceVersion, targetStatus);
        callback.checkConcreteResourceInDiffusionValidation(srmResourceVersion, targetStatus);
    }

    /**
     * Makes validations to reject production validation
     */
    private void checkResourceInRejectProductionValidation(String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is reject
        if (ProcStatusEnum.VALIDATION_REJECTED.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToRejectProductionValidation);
        }

        // Check other conditions
        callback.checkConcreteResourceInRejectProductionValidation(srmResourceVersion, targetStatus);
    }

    /**
     * Makes validations to reject diffusion validation
     */
    private void checkResourceInRejectDiffusionValidation(String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is reject
        if (ProcStatusEnum.VALIDATION_REJECTED.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToRejectDiffusionValidation);
        }

        // Check other conditions
        callback.checkConcreteResourceInRejectDiffusionValidation(srmResourceVersion, targetStatus);
    }

    /**
     * Makes validations to publish internally. Also revalidates conditions that were checked to go previous statuses.
     */
    private void checkResourceInInternallyPublished(ServiceContext ctx, String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is publish internally
        if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToPublishInternally);
        }

        // Check other conditions
        checkResourceInDiffusionValidation(ctx, urn, srmResourceVersion, targetStatus);
        callback.checkConcreteResourceInInternallyPublished(ctx, srmResourceVersion, targetStatus);
    }

    /**
     * Makes validations to publish externally. Also revalidates conditions that were checked to go previous statuses.
     */
    private void checkResourceInExternallyPublished(ServiceContext ctx, String urn, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException {

        // Check current proc status if target status is publish externally
        if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(targetStatus)) {
            checkProcStatus(srmResourceVersion, procStatusToPublishExternally);
        }

        // Check maintainer
        checkMaintainerExternallyPublished(ctx, urn, srmResourceVersion);

        // Check other conditions
        checkResourceInInternallyPublished(ctx, urn, srmResourceVersion, targetStatus);
        callback.checkConcreteResourceInExternallyPublished(ctx, srmResourceVersion, targetStatus);
    }

    /**
     * Checks proc status resource in proc status expected and throws exceptions if it is incorrect
     */
    private void checkProcStatus(Object srmResourceVersion, ProcStatusEnum[] expecteds) throws MetamacException {
        SrmLifeCycleMetadata lifeCycle = callback.getLifeCycleMetadata(srmResourceVersion);
        ProcStatusEnum actual = lifeCycle.getProcStatus();
        if (!ArrayUtils.contains(expecteds, actual)) {
            String[] procStatusString = SrmServiceUtils.procStatusEnumToString(expecteds);
            List<MetamacExceptionItem> exceptionItems = new ArrayList<MetamacExceptionItem>();
            exceptionItems.add(callback.buildExceptionItemWrongProcStatus(srmResourceVersion, procStatusString));
            throw MetamacExceptionBuilder.builder().withExceptionItems(exceptionItems).build();
        }
    }

    private void checkInvocation(String urn) throws MetamacException {
        List<MetamacExceptionItem> exceptions = new ArrayList<MetamacExceptionItem>();
        ValidationUtils.checkParameterRequired(urn, ServiceExceptionParameters.URN, exceptions);
        ExceptionUtils.throwIfException(exceptions);
    }

    private void checkMaintainerExternallyPublished(ServiceContext ctx, String urn, Object srmResourceVersion) throws MetamacException {
        if (!SdmxSrmUtils.isAgencySchemeSdmx(urn)) {
            Organisation maintainer = callback.getMaintainableArtefact(srmResourceVersion).getMaintainer();
            OrganisationSchemeVersionMetamac agencyScheme = organisationsService.retrieveOrganisationSchemeByOrganisationUrn(ctx, maintainer.getNameableArtefact().getUrn());
            if (!ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(agencyScheme.getLifeCycleMetadata().getProcStatus())) {
                throw MetamacExceptionBuilder.builder().withExceptionItems(ServiceExceptionType.ORGANISATION_SCHEME_NOT_EXTERNALLY_PUBLISHED)
                        .withMessageParameters(agencyScheme.getMaintainableArtefact().getUrn()).build();
            }
        }
    }

    /**
     * Callback to implement the specific operations in concrete class
     */
    public interface LifeCycleCallback {

        // Operations to retrieve, find...
        public Object retrieveSrmResourceByProcStatus(String urn, ProcStatusEnum[] procStatus) throws MetamacException;
        public Object updateSrmResource(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public SrmLifeCycleMetadata getLifeCycleMetadata(Object srmResourceVersion);
        public MaintainableArtefact getMaintainableArtefact(Object srmResourceVersion);
        public List<Object> findSrmResourceVersionsWithLowerVersionInProcStatus(ServiceContext ctx, Object srmResourceVersion, ProcStatusEnum... procStatus);

        // Conditions to update state
        public void checkConcreteResourceInProductionValidation(ServiceContext ctx, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException;
        public void checkConcreteResourceInDiffusionValidation(Object srmResourceVersion, ProcStatusEnum targetStatus);
        public void checkConcreteResourceInRejectProductionValidation(Object srmResourceVersion, ProcStatusEnum targetStatus);
        public void checkConcreteResourceInRejectDiffusionValidation(Object srmResourceVersion, ProcStatusEnum targetStatus);
        public void checkConcreteResourceInInternallyPublished(ServiceContext ctx, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException;
        public void checkConcreteResourceInExternallyPublished(ServiceContext ctx, Object srmResourceVersion, ProcStatusEnum targetStatus) throws MetamacException;

        // Validity, final, public, additional actions
        public Object executeBeforeSendProductionValidation(ServiceContext ctx, Object srmResourceVersion);
        public Object publishInternallyConcreteResource(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public Object markSrmResourceAsFinal(ServiceContext ctx, Object srmResourceVersion, Boolean forceLastestFinal) throws MetamacException;
        public Object markSrmResourceAsPublic(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public Object startSrmResourceValidity(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public Object endSrmResourceValidity(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;

        // Other
        public MetamacExceptionItem buildExceptionItemWrongProcStatus(Object srmResourceVersion, String[] procStatusExpecteds);
        public Boolean canHaveCategorisations();
        /**
         * Whether this kind of resource can be the enumeration of the representation of a DSD component, which is the only way a DSD can end up referencing it. Only codelists and concept schemes
         * can, so for the rest there is no point in looking for the DSDs that use them.
         */
        public Boolean canBeUsedAsDsdComponentRepresentation();
        public Object mergeTemporal(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public Boolean isTemporalToPublishExternally(ServiceContext ctx, Object srmResourceVersion) throws MetamacException;
        public SendStreamMessageResult notifyPublicationAfterCommit(Object message);
        public SendStreamMessageResult notifyPublication(Object message);
    }

    /**
     * Registers an afterCommit hook to notify associated DSDs once the current transaction commits.
     * <p>
     * The call to {@code notifyAssociatedDsds} is wrapped in a {@link TransactionTemplate} with
     * {@code PROPAGATION_REQUIRES_NEW} because {@code afterCommit} runs while the outer transaction's
     * synchronizations are still active on the thread (cleanup has not yet occurred). Using
     * {@code PROPAGATION_REQUIRED} would reuse the existing synchronization context without binding a
     * new {@code EntityManager}, causing {@code FlushingInterceptorBase} — an {@code @AfterReturning}
     * AOP advice on {@code sendMessage} — to call {@code entityManager.flush()} with no active
     * transaction, throwing {@code TransactionRequiredException}. {@code PROPAGATION_REQUIRES_NEW}
     * suspends the existing synchronizations, creates a fresh transaction context with its own
     * {@code EntityManager} binding, and restores the previous state on completion.
     */
    private void scheduleAssociatedDsdsNotification(final ServiceContext ctx, final Object srmResourceVersion) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {

            @Override
            public void afterCommit() {
                TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
                txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                txTemplate.execute(new TransactionCallbackWithoutResult() {

                    @Override
                    protected void doInTransactionWithoutResult(TransactionStatus status) {
                        notifyAssociatedDsds(ctx, srmResourceVersion);
                    }
                });
            }
        });
    }

    /**
     * Notifies associated externally-published DSDs when a resource is republished via temporal version.
     * Sends Kafka messages for each associated DSD and creates an error notification if any fail.
     */
    private void notifyAssociatedDsds(ServiceContext ctx, Object srmResourceVersion) {
        String urn = callback.getMaintainableArtefact(srmResourceVersion).getUrn();
        try {
            List<DataStructureDefinitionVersionMetamac> publishedDsds = dataStructureDefinitionMetamacService.retrievePublishedDataStructureDefinitionVersionsByComponentUrn(ctx, urn);
            List<DataStructureDefinitionVersionMetamac> failedDsds = new ArrayList<DataStructureDefinitionVersionMetamac>();
            for (DataStructureDefinitionVersionMetamac dsd : publishedDsds) {
                DataStructureDefinitionVersionMetamac failed = sendDsdNotification(dsd, urn);
                if (failed != null) {
                    failedDsds.add(failed);
                }
            }
            if (!failedDsds.isEmpty()) {
                try {
                    noticesRestInternalService.createDsdStreamMessageErrorNotification(ctx, urn, failedDsds);
                } catch (MetamacException noticeException) {
                    LOG.error("Error sending error notification for DSD kafka messages after resource {} temporal republish", urn, noticeException);
                }
            }
        } catch (MetamacException e) {
            LOG.warn("Failed to find DSDs for resource {} during temporal republish notification", urn, e);
        }
    }

    private DataStructureDefinitionVersionMetamac sendDsdNotification(DataStructureDefinitionVersionMetamac dsd, String sourceUrn) {
        try {
            streamMessagingService.sendMessage(dsd, dsdStreamMessagingCallback);
            return null;
        } catch (Exception e) {
            LOG.warn("Failed to send DSD notification for DSD {} after resource {} temporal republish", new Object[]{dsd.getMaintainableArtefact().getUrn(), sourceUrn, e});
            return dsd;
        }
    }

    @Override
    public ResourceVersionPublicationResult<?> resendMessage(ServiceContext ctx, Object srmResourceVersion) throws MetamacException {

        SendStreamMessageResult sendStreamMessageResult = callback.notifyPublication(srmResourceVersion);
        return new ResourceVersionPublicationResult<>(sendStreamMessageResult.getContent(), sendStreamMessageResult.getExceptions(), srmResourceVersion);
    }
}
