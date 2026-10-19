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
-- Medido con Glowroot: esas consultas se ejecutan 7 veces por cada DSD publicado.
--
-- Las mismas dos uniones aparecen en la comprobación de recursos relacionados de la publicación
-- interna, que busca qué DSD usan un recurso dado. Esa consulta, además, filtra por el URN del
-- artefacto, y sobre esa columna sólo existe un índice GIN de trigramas, pensado para búsquedas por
-- fragmento: sirve para la igualdad, pero mucho peor que un btree. Medido con Glowroot: 2,24 segundos
-- por cada DSD, devolviendo cero filas.
-- --------------------------------------------------------------------------------------------------

CREATE INDEX IX_TB_STRVERSION_COMPLIST_SV_FK ON TB_STRVERSION_COMPONENTLIST USING BTREE (STRUCTURE_VERSION_FK);

CREATE INDEX IX_TB_COMPLIST_COMPONENT_CL_FK ON TB_COMPONENTLIST_COMPONENT USING BTREE (COMPONENT_LIST_FK);

CREATE INDEX IX_TB_ANNOTABLE_ARTEFACTS_URN ON TB_ANNOTABLE_ARTEFACTS USING BTREE (URN);

commit;
