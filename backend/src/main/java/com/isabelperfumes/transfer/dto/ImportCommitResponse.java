package com.isabelperfumes.transfer.dto;

import java.util.List;

/** Resumen devuelto al confirmar la importación. */
public record ImportCommitResponse(
        int creados,
        int actualizados,
        List<ImportError> errores
) {
}
