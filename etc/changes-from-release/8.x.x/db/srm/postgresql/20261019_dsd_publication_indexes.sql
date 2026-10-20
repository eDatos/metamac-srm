-- --------------------------------------------------------------------------------------------------
-- EDATOS-5967 - Permitir operaciones de ciclo de vida para DSD. Operaciones en batch
--
-- Se crean índices para acelerar la publicación de DSD.
--
-- Al validar la publicación se comprueba si quedan anotaciones sin traducir, recorriendo las listas
-- de componentes de la versión de estructura y los componentes de cada lista. Esas consultas filtran
-- por STRUCTURE_VERSION_FK y unen por COMPONENT_LIST_FK, y en las dos tablas de unión esas columnas
-- ocupan la SEGUNDA posición de la clave primaria, por lo que el índice de la clave primaria no las
-- cubre: un índice compuesto sólo sirve si la columna buscada va primera.
--
--   TB_STRVERSION_COMPONENTLIST  PK (COMPONENT_LIST_FK, STRUCTURE_VERSION_FK) -> se busca por la 2a
--   TB_COMPONENTLIST_COMPONENT   PK (COMPONENT_FK, COMPONENT_LIST_FK)         -> se busca por la 2a
--
-- Las mismas dos uniones aparecen en la comprobación de recursos relacionados de la publicación
-- interna, que busca qué DSD usan un recurso dado. Esa consulta, además, filtra por el URN del
-- artefacto.
-- --------------------------------------------------------------------------------------------------

CREATE INDEX pk_tb_strversion_componentlist_structure_version_fk ON tb_strversion_componentlist USING btree (structure_version_fk);

CREATE INDEX pk_tb_componentlist_component_component_list_fk ON tb_componentlist_component USING btree (component_list_fk);

CREATE INDEX pk_tb_annotable_artefacts_urn ON tb_annotable_artefacts USING btree (urn);

commit;
