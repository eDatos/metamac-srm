package org.siemac.metamac.srm.web.shared;

public class WebMessageExceptionsConstants {

    public static final String MAINTAINABLE_ARTEFACT_ERROR_RELATED_OPERATION_NOT_EXTERNALLY_PUBLISHED = "exception.srm.maintainable_artefact.related_operation_not_externally_published";
    public static final String MAINTAINABLE_ARTEFACT_ERROR_WRONG_PROC_STATUS_FOR_TRANSITION           = "exception.srm.maintainable_artefact.wrong_proc_status_for_transition";
    public static final String MAINTAINABLE_ARTEFACT_ERROR_TEMPORAL_VERSION_IN_BULK                   = "exception.srm.maintainable_artefact.temporal_version_in_bulk";
    public static final String MAINTAINABLE_ARTEFACT_ERROR_NON_DEFAULT_MAINTAINER_IN_BULK             = "exception.srm.maintainable_artefact.non_default_maintainer_in_bulk";
    public static final String MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_IN_BULK                   = "exception.srm.maintainable_artefact.unexpected_error_in_bulk";
    public static final String MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_SENDING_NOTIFICATION      = "exception.srm.maintainable_artefact.unexpected_error_sending_notification";

    // Parent node of the error tree of a bulk life cycle operation: one per failed resource, identified by its URN, with the original causes hanging below
    public static final String ERROR_SEND_RESOURCE_TO_PRODUCTION_VALIDATION                           = "exception.srm.life_cycle.send_to_production_validation";
    public static final String ERROR_SEND_RESOURCE_TO_DIFFUSION_VALIDATION                            = "exception.srm.life_cycle.send_to_diffusion_validation";
    public static final String ERROR_REJECT_RESOURCE_VALIDATION                                       = "exception.srm.life_cycle.reject_validation";
    public static final String ERROR_PUBLISH_RESOURCE_INTERNALLY                                      = "exception.srm.life_cycle.publish_internally";
    public static final String ERROR_PUBLISH_RESOURCE_EXTERNALLY                                      = "exception.srm.life_cycle.publish_externally";
    public static final String ERROR_UNEXPECTED_PROC_STATUS_REQUESTED                                 = "exception.srm.life_cycle.unexpected_proc_status_requested";

    public static final String REST_API_STATISTICAL_OPERATIONS_INVOCATION_ERROR_404                   = "exception.access_control.api.statistical_operations.invocation.404";
    public static final String REST_API_STATISTICAL_OPERATIONS_INVOCATION_ERROR_UNKNOWN               = "exception.access_control.api.statistical_operations.invocation.unknown";

    public static final String RESOURCE_SUCCESSFUL_IMPORTATION                                        = "message.resource.successful_importation";
    public static final String SIMPLE_RESOURCE_SUCCESSFUL_IMPORTATION                                 = "message.resource.simple.successful_importation";
    public static final String RESOURCE_IMPORTATION_PLANNED_IN_BACKGROUND                             = "message.resource.importation_planned_in_background";

    public static final String RESOURCE_EXPORTATION_ZIP_CREATION_ERROR                                = "message.resource.exportation_zip_creation_error";
    public static final String RESOURCE_EXPORTATION_FILE_PREPARATION_ERROR                            = "message.resource.exportation_file_preparation_error";

    public static final String IMPORTATION_SHAPE_NOT_FOUND_IN_ZIP                                     = "exception.resource.importation.shp_not_found";
}
