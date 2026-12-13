package com.isabelperfumes.transfer;

import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.transfer.dto.ImportRowStatus;

/**
 * Resultado de resolver una fila contra la base de datos:
 * estado (CREAR / ACTUALIZAR / ERROR), mensaje y, si hay que actualizar,
 * el perfume existente (null solo en la vista previa cuando la fila
 * coincide con otra del mismo archivo que se creará).
 */
record ResolvedImportRow(NormalizedImportRow row, ImportRowStatus estado,
        String mensaje, Perfume target) {
}
