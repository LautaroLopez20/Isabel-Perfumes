package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.transfer.dto.ImportCommitResponse;
import com.isabelperfumes.transfer.dto.ImportError;
import com.isabelperfumes.transfer.dto.ImportRowResponse;
import com.isabelperfumes.transfer.dto.ImportRowStatus;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Importación de perfumes desde JSON o CSV.
 *
 * <ul>
 *   <li>{@link #preview(MultipartFile)}: parsea, normaliza y resuelve cada
 *       fila contra la BD sin escribir nada (solo lectura).</li>
 *   <li>{@link #commit(MultipartFile)}: re-valida el archivo desde cero
 *       (no hay estado en el servidor entre preview y commit) y persiste,
 *       en una sola transacción, únicamente las filas válidas.</li>
 * </ul>
 *
 * Upsert: por {@code id} si la fila lo trae (y existe); si no, por
 * {@code nombre + marca + presentacion_ml} sin distinguir mayúsculas.
 * Las imágenes nunca se importan.
 */
@Service
@Transactional
public class ImportService {

    private final PerfumeRepository perfumeRepository;
    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final ImportFileParser parser;

    public ImportService(PerfumeRepository perfumeRepository,
            FamiliaOlfativaRepository familiaOlfativaRepository, ImportFileParser parser) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.parser = parser;
    }

    /** Vista previa: una fila por registro con estado, mensaje y datos. */
    @Transactional(readOnly = true)
    public List<ImportRowResponse> preview(MultipartFile file) {
        List<ImportRawRow> rawRows = parser.parse(file);
        Map<String, FamiliaOlfativa> familias = loadFamilias();
        Map<String, Integer> creadasEnArchivo = new HashMap<>();
        List<ImportRowResponse> result = new ArrayList<>();
        for (ImportRawRow raw : rawRows) {
            NormalizedImportRow row = ImportRowNormalizer.normalize(raw, familias);
            ResolvedImportRow resolved = resolve(row, familias, creadasEnArchivo);
            result.add(new ImportRowResponse(row.fila(), resolved.estado(),
                    resolved.mensaje(), row.datos()));
        }
        return result;
    }

    /**
     * Confirmación: re-valida todo el archivo y guarda solo las filas
     * válidas en una única transacción. Las filas con ERROR se reportan y
     * no se importan.
     */
    public ImportCommitResponse commit(MultipartFile file) {
        List<ImportRawRow> rawRows = parser.parse(file);
        Map<String, FamiliaOlfativa> familias = loadFamilias();
        Map<String, Integer> creadasEnArchivo = new HashMap<>();
        int creados = 0;
        int actualizados = 0;
        List<ImportError> errores = new ArrayList<>();
        for (ImportRawRow raw : rawRows) {
            NormalizedImportRow row = ImportRowNormalizer.normalize(raw, familias);
            ResolvedImportRow resolved = resolve(row, familias, creadasEnArchivo);
            if (resolved.estado() == ImportRowStatus.ERROR) {
                errores.add(new ImportError(row.fila(), resolved.mensaje()));
                continue;
            }
            if (resolved.estado() == ImportRowStatus.CREAR) {
                perfumeRepository.save(build(row));
                creados++;
            } else {
                Perfume target = resolved.target();
                if (target == null) {
                    errores.add(new ImportError(row.fila(),
                            "No se pudo resolver la fila para actualizarla"));
                    continue;
                }
                apply(row, target);
                perfumeRepository.save(target);
                actualizados++;
            }
            // Visibilidad inmediata para las filas siguientes del mismo archivo.
            perfumeRepository.flush();
        }
        return new ImportCommitResponse(creados, actualizados, List.copyOf(errores));
    }

    /**
     * Resuelve una fila contra el estado actual. Las claves creadas por
     * filas anteriores del mismo archivo se registran en
     * {@code creadasEnArchivo} para que la vista previa marque las filas
     * repetidas como ACTUALIZAR (en el commit, la BD ya las ve).
     */
    private ResolvedImportRow resolve(NormalizedImportRow row,
            Map<String, FamiliaOlfativa> familias, Map<String, Integer> creadasEnArchivo) {
        if (!row.valida()) {
            return new ResolvedImportRow(row, ImportRowStatus.ERROR,
                    String.join("; ", row.errores()), null);
        }
        String key = ImportValues.productKey(row.nombre(), row.marca(), row.presentacionMl());
        List<Perfume> matches = perfumeRepository.findSameProduct(
                row.nombre(), row.marca(), row.presentacionMl());

        if (row.id() != null) {
            Perfume target = perfumeRepository.findById(row.id()).orElse(null);
            if (target == null) {
                return new ResolvedImportRow(row, ImportRowStatus.ERROR,
                        "No existe un perfume con id " + row.id(), null);
            }
            boolean conflicto = matches.stream().anyMatch(m -> !row.id().equals(m.getId()))
                    || creadasEnArchivo.containsKey(key);
            if (conflicto) {
                return new ResolvedImportRow(row, ImportRowStatus.ERROR,
                        "Ya existe un perfume con ese nombre, marca y presentación", null);
            }
            return new ResolvedImportRow(row, ImportRowStatus.ACTUALIZAR,
                    "Se actualizará el perfume existente", target);
        }

        if (matches.size() > 1) {
            return new ResolvedImportRow(row, ImportRowStatus.ERROR,
                    "Hay más de un perfume con ese nombre, marca y presentación (ambiguo)",
                    null);
        }
        if (matches.size() == 1) {
            return new ResolvedImportRow(row, ImportRowStatus.ACTUALIZAR,
                    "Se actualizará el perfume existente", matches.get(0));
        }
        Integer creadaEnFila = creadasEnArchivo.get(key);
        if (creadaEnFila != null) {
            return new ResolvedImportRow(row, ImportRowStatus.ACTUALIZAR,
                    "Coincide con la fila " + creadaEnFila + " del mismo archivo", null);
        }
        creadasEnArchivo.put(key, row.fila());
        return new ResolvedImportRow(row, ImportRowStatus.CREAR,
                "Se creará un nuevo perfume", null);
    }

    private Map<String, FamiliaOlfativa> loadFamilias() {
        Map<String, FamiliaOlfativa> familias = new HashMap<>();
        for (FamiliaOlfativa familia : familiaOlfativaRepository.findAll()) {
            familias.put(ImportValues.normalizeFamiliaKey(familia.getNombre()), familia);
        }
        return familias;
    }

    private Perfume build(NormalizedImportRow row) {
        BigDecimal precio = row.precio() == null ? null : row.precio().setScale(2, RoundingMode.HALF_UP);
        BigDecimal precioOferta = row.precioOferta() == null ? null : row.precioOferta().setScale(2, RoundingMode.HALF_UP);
        return new Perfume(row.nombre(), row.marca(), row.replica(), row.descripcion(),
                row.familia(), row.genero(), row.presentacionMl(), row.concentracion(),
                precio, precioOferta, row.stock(), row.destacado(), row.nuevo(),
                row.piramideOlfativa());
    }

    /** Upsert por actualización: la fila reemplaza todos los campos. */
    private void apply(NormalizedImportRow row, Perfume target) {
        target.setNombre(row.nombre());
        target.setMarca(row.marca());
        target.setReplica(row.replica());
        target.setDescripcion(row.descripcion());
        target.setFamiliaOlfativa(row.familia());
        target.setGenero(row.genero());
        target.setPresentacionMl(row.presentacionMl());
        target.setConcentracion(row.concentracion());
        target.setPrecio(row.precio() == null ? null : row.precio().setScale(2, RoundingMode.HALF_UP));
        target.setPrecioOferta(row.precioOferta() == null ? null : row.precioOferta().setScale(2, RoundingMode.HALF_UP));
        target.setStock(row.stock());
        target.setDestacado(row.destacado());
        target.setNuevo(row.nuevo());
        target.setPiramideOlfativa(row.piramideOlfativa());
    }
}
