package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.catalog.dto.ImagenOrdenRequest;
import com.isabelperfumes.catalog.dto.ImagenResponse;
import com.isabelperfumes.media.ImageStorage;
import com.isabelperfumes.media.ImageDeletionEvent;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests del servicio de imágenes con el diseño del agregado {@link Perfume}:
 * el service carga el perfume, aplica addImagen/removeImagen/reorderImagenes
 * y persiste por cascade con {@code perfumeRepository.save}; ya no se hace
 * {@code imagenRepository.save/delete/saveAll}.
 */
class ImagenServiceTest {

    private static final long PERFUME_ID = 10L;

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);
    private final ImageStorage imageStorage = mock(ImageStorage.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

    private final ImagenService service =
            new ImagenService(perfumeRepository, imagenRepository, imageStorage, eventPublisher);

    private Perfume perfume() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Fresca");
        familia.setId(1L);
        Perfume perfume = new Perfume("Aqua", "Marca", false, null, familia, Genero.UNISEX, 100,
                Concentracion.EDT, new BigDecimal("10000"), null, 5, false, false, null);
        perfume.setId(PERFUME_ID);
        return perfume;
    }

    private Imagen imagen(Long id, int orden, boolean principal) {
        Perfume perfume = perfume();
        Imagen imagen = new Imagen(perfume,
                "https://res.cloudinary.com/demo/image/upload/" + id + ".jpg",
                "isabel-perfumes/imagen-" + id, orden, principal);
        imagen.setId(id);
        return imagen;
    }

    /**
     * Arma un perfume cuya colección interna contiene las imágenes dadas.
     * El nuevo diseño opera sobre el agregado (y persiste por cascade), así
     * que el stub de {@code findById} debe devolver el agregado con sus
     * imágenes cargadas; por eso las imágenes se reasignan a este perfume.
     */
    private Perfume perfumeConImagenes(Imagen... imagenes) {
        Perfume perfume = perfume();
        List<Imagen> lista = new ArrayList<>(List.of(imagenes));
        for (Imagen img : lista) {
            img.setPerfume(perfume);
        }
        ReflectionTestUtils.setField(perfume, "imagenes", lista);
        return perfume;
    }

    /** El perfume existe y {@code save} devuelve la entidad, como JPA. */
    private void stubPerfume(Perfume perfume) {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.of(perfume));
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void stubPerfumeExists() {
        stubPerfume(perfume());
    }

    private MultipartFile file(String nombre, String contentType) {
        return new MockMultipartFile("files", nombre, contentType, "contenido".getBytes());
    }

    private boolean estaEnElPerfume(Perfume perfume, Long imagenId) {
        return perfume.getImagenes().stream().anyMatch(img -> img.getId().equals(imagenId));
    }

    @Test
    void uploadFirstImageBecomesPrincipal() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any()))
                .thenReturn(new com.isabelperfumes.media.StoredImage("https://res.cloudinary.com/demo/a.jpg",
                        "isabel-perfumes/a"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("a.jpg", "image/jpeg")));

        assertEquals(1, responses.size());
        assertEquals(0, responses.get(0).orden());
        assertTrue(responses.get(0).principal());

        ArgumentCaptor<Perfume> captor = ArgumentCaptor.forClass(Perfume.class);
        verify(perfumeRepository).save(captor.capture());
        Imagen guardada = captor.getValue().getImagenes().get(0);
        assertTrue(guardada.isPrincipal());
        assertEquals("isabel-perfumes/a", guardada.getPublicId());
    }

    @Test
    void uploadKeepsExistingPrincipalAndOrdersAfterExisting() {
        Imagen principalExistente = imagen(1L, 0, true);
        stubPerfume(perfumeConImagenes(principalExistente));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principalExistente));
        when(imageStorage.upload(any()))
                .thenReturn(new com.isabelperfumes.media.StoredImage("https://res.cloudinary.com/demo/b.jpg",
                        "isabel-perfumes/b"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("b.png", "image/png")));

        assertEquals(1, responses.size());
        assertEquals(1, responses.get(0).orden());
        assertFalse(responses.get(0).principal());
        assertTrue(principalExistente.isPrincipal());
    }

    @Test
    void uploadContinuesAfterMaxOrdenWhenThereAreGapsFromDeletedImages() {
        // La imagen de orden 1 fue borrada: queda un hueco (0 y 2).
        Imagen principalExistente = imagen(1L, 0, true);
        Imagen conHueco = imagen(3L, 2, false);
        stubPerfume(perfumeConImagenes(principalExistente, conHueco));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principalExistente, conHueco));
        when(imageStorage.upload(any()))
                .thenReturn(new com.isabelperfumes.media.StoredImage("https://res.cloudinary.com/demo/c.jpg",
                        "isabel-perfumes/c"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("c.jpg", "image/jpeg")));

        assertEquals(1, responses.size());
        assertEquals(3, responses.get(0).orden());
        assertFalse(responses.get(0).principal());
    }

    @Test
    void uploadRejectsMoreThanFiveImages() {
        List<Imagen> existentes = new ArrayList<>();
        for (long i = 1; i <= 4; i++) {
            existentes.add(imagen(i, (int) i - 1, i == 1));
        }
        stubPerfume(perfumeConImagenes(existentes.toArray(new Imagen[0])));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(existentes);

        List<MultipartFile> files = List.of(
                file("nueva1.jpg", "image/jpeg"),
                file("nueva2.jpg", "image/jpeg"));

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, files));
        verify(imageStorage, never()).upload(any());
        verify(perfumeRepository, never()).save(any(Perfume.class));
    }

    @Test
    void uploadRejectsSixFilesOnEmptyPerfume() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        List<MultipartFile> files = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            files.add(file("f" + i + ".jpg", "image/jpeg"));
        }

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, files));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadAcceptsExactlyFiveImages() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any())).thenAnswer(invocation -> {
            MultipartFile file = invocation.getArgument(0);
            return new com.isabelperfumes.media.StoredImage(
                    "https://res.cloudinary.com/demo/" + file.getOriginalFilename(),
                    "isabel-perfumes/" + file.getOriginalFilename());
        });
        List<MultipartFile> files = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            files.add(file("perfume-" + i + ".jpg", "image/jpeg"));
        }

        List<ImagenResponse> responses = service.upload(PERFUME_ID, files);

        assertEquals(5, responses.size());
        assertEquals(List.of(0, 1, 2, 3, 4),
                responses.stream().map(ImagenResponse::orden).toList());
        assertTrue(responses.get(0).principal());
        assertEquals(1L, responses.stream().filter(ImagenResponse::principal).count());
        // Las 5 se persisten juntas guardando el agregado (cascade).
        ArgumentCaptor<Perfume> captor = ArgumentCaptor.forClass(Perfume.class);
        verify(perfumeRepository).save(captor.capture());
        assertEquals(5, captor.getValue().getImagenes().size());
    }

    @Test
    void uploadAcceptsFileByExtensionWhenContentTypeIsGeneric() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any())).thenReturn(new com.isabelperfumes.media.StoredImage(
                "https://res.cloudinary.com/demo/generic.png", "isabel-perfumes/generic"));

        List<ImagenResponse> responses = service.upload(PERFUME_ID,
                List.of(file("perfume.PNG", "application/octet-stream")));

        assertEquals(1, responses.size());
        verify(imageStorage).upload(any());
    }

    @Test
    void uploadRejectsInvalidFileType() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile notas = file("notas.txt", "text/plain");

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(notas)));
        verify(imageStorage, never()).upload(any());
        verify(perfumeRepository, never()).save(any(Perfume.class));
    }

    @Test
    void uploadRejectsGifEvenWithImageContentType() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile gif = file("animacion.gif", "image/gif");

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(gif)));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadRejectsFileBiggerThanTenMb() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile gigante = new MockMultipartFile("files", "grande.jpg", "image/jpeg",
                new byte[(int) ImagenService.MAX_TAMANIO_BYTES + 1]);

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(gigante)));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadRejectsMissingPerfume() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.upload(PERFUME_ID, List.of(file("a.jpg", "image/jpeg"))));
    }

    @Test
    void uploadRejectsEmptyFileList() {
        stubPerfumeExists();

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, List.of()));
    }

    @Test
    void uploadCleansUpAlreadyUploadedFilesWhenStorageFails() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any()))
                .thenReturn(new com.isabelperfumes.media.StoredImage("https://res.cloudinary.com/demo/first.jpg",
                        "isabel-perfumes/first"))
                .thenThrow(new com.isabelperfumes.common.ImageStorageException("Cloudinary caído"));

        assertThrows(com.isabelperfumes.common.ImageStorageException.class, () -> service.upload(PERFUME_ID,
                List.of(file("one.jpg", "image/jpeg"), file("two.jpg", "image/jpeg"))));

        verify(imageStorage).delete("isabel-perfumes/first");
        verify(perfumeRepository, never()).save(any(Perfume.class));
    }

    @Test
    void deleteRemovesRowAndPublishesEvent() {
        Imagen principal = imagen(1L, 0, true);
        Imagen hermana = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        Perfume perfume = perfumeConImagenes(principal, hermana, tercera);
        stubPerfume(perfume);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(principal));

        service.delete(1L);

        // La fila se elimina por orphanRemoval al guardar el agregado.
        assertFalse(estaEnElPerfume(perfume, 1L));
        verify(perfumeRepository).save(perfume);
        // Ya no se llama directo a imageStorage.delete; el evento se publica
        // para que el listener lo elimine después del commit.
        verify(imageStorage, never()).delete(anyString());
        // Verificar que se publicó el evento con el publicId correcto
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/imagen-1"));
        // La de menor orden entre las restantes queda como principal.
        assertTrue(hermana.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void deleteNonPrincipalKeepsCurrentPrincipal() {
        Imagen principal = imagen(1L, 0, true);
        Imagen noPrincipal = imagen(2L, 1, false);
        Perfume perfume = perfumeConImagenes(principal, noPrincipal);
        stubPerfume(perfume);
        when(imagenRepository.findById(2L)).thenReturn(Optional.of(noPrincipal));

        service.delete(2L);

        assertFalse(estaEnElPerfume(perfume, 2L));
        verify(perfumeRepository).save(perfume);
        // Ya no se llama directo a imageStorage.delete; se publica evento.
        verify(imageStorage, never()).delete(anyString());
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/imagen-2"));
        assertTrue(principal.isPrincipal());
        assertFalse(noPrincipal.isPrincipal());
    }

    @Test
    void deleteWithoutPublicIdDoesNotCallStorage() {
        Imagen sinPublicId = new Imagen(perfume(), "https://img/sin-public-id.jpg", null, 0, true);
        sinPublicId.setId(5L);
        Perfume perfume = perfumeConImagenes(sinPublicId);
        stubPerfume(perfume);
        when(imagenRepository.findById(5L)).thenReturn(Optional.of(sinPublicId));

        service.delete(5L);

        assertFalse(estaEnElPerfume(perfume, 5L));
        verify(perfumeRepository).save(perfume);
        verify(imageStorage, never()).delete(anyString());
        // Sin publicId, no debería publicarse ningún evento de eliminación.
        verify(eventPublisher, never()).publishEvent(any(ImageDeletionEvent.class));
    }

    @Test
    void deleteNonPrincipalWithoutAnyPrincipalPromotesLowestOrder() {
        Imagen primera = imagen(1L, 0, false);
        Imagen borrada = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        Perfume perfume = perfumeConImagenes(primera, borrada, tercera);
        stubPerfume(perfume);
        when(imagenRepository.findById(2L)).thenReturn(Optional.of(borrada));

        service.delete(2L);

        assertFalse(estaEnElPerfume(perfume, 2L));
        verify(perfumeRepository).save(perfume);
        // La eliminación remota ocurre vía evento AFTER_COMMIT, no directa.
        verify(imageStorage, never()).delete(anyString());
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/imagen-2"));
        assertTrue(primera.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void deleteLastImageLeavesNoPrincipal() {
        Imagen unica = imagen(1L, 0, true);
        Perfume perfume = perfumeConImagenes(unica);
        stubPerfume(perfume);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(unica));

        service.delete(1L);

        assertTrue(perfume.getImagenes().isEmpty());
        verify(perfumeRepository).save(perfume);
        // La eliminación remota ocurre vía evento AFTER_COMMIT, no directa.
        verify(imageStorage, never()).delete(anyString());
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/imagen-1"));
    }

    @Test
    void deleteMissingImageThrowsNotFound() {
        when(imagenRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(99L));
    }

    @Test
    void deletePublishesEventAndDoesNotCallStorageDirectly() {
        Imagen principal = imagen(1L, 0, true);
        Perfume perfume = perfumeConImagenes(principal);
        stubPerfume(perfume);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(principal));

        service.delete(1L);

        // El service ya no llama directo a imageStorage.delete; publica evento en su lugar.
        verify(imageStorage, never()).delete(anyString());
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/imagen-1"));
        // El service completa normalmente; la excepción de Cloudinary se captura
        // en el listener después del commit y no propaga.
        verifyNoMoreInteractions(eventPublisher);
    }

    @Test
    void reorderAssignsOrderAndMarksProvidedPrincipal() {
        Imagen primera = imagen(1L, 0, true);
        Imagen segunda = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        Perfume perfume = perfumeConImagenes(primera, segunda, tercera);
        stubPerfume(perfume);
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(primera, segunda, tercera));

        List<ImagenResponse> responses = service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(3L, 1L, 2L), 3L));

        assertEquals(List.of(3L, 1L, 2L),
                responses.stream().map(ImagenResponse::id).toList());
        assertEquals(0, responses.get(0).orden());
        assertEquals(1, responses.get(1).orden());
        assertEquals(2, responses.get(2).orden());
        assertTrue(tercera.isPrincipal());
        assertFalse(primera.isPrincipal());
        assertFalse(segunda.isPrincipal());
        // El nuevo orden se persiste guardando el agregado (cascade).
        verify(perfumeRepository).save(perfume);
        assertEquals(List.of(tercera, primera, segunda), perfume.getImagenes());
    }

    @Test
    void reorderKeepsCurrentPrincipalWhenNoneProvided() {
        Imagen primera = imagen(1L, 0, true);
        Imagen segunda = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        Perfume perfume = perfumeConImagenes(primera, segunda, tercera);
        stubPerfume(perfume);
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(primera, segunda, tercera));

        List<ImagenResponse> responses =
                service.reorder(PERFUME_ID, new ImagenOrdenRequest(List.of(2L, 3L, 1L), null));

        assertEquals(List.of(2L, 3L, 1L),
                responses.stream().map(ImagenResponse::id).toList());
        assertTrue(primera.isPrincipal());
        assertFalse(segunda.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void reorderWithUnknownIdThrowsBadRequest() {
        Imagen una = imagen(1L, 0, true);
        Imagen dos = imagen(2L, 1, false);
        stubPerfume(perfumeConImagenes(una, dos));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(una, dos));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 2L, 99L), null)));
    }

    @Test
    void reorderWithDuplicateIdsThrowsBadRequest() {
        Imagen una = imagen(1L, 0, true);
        Imagen dos = imagen(2L, 1, false);
        stubPerfume(perfumeConImagenes(una, dos));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(una, dos));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 1L, 2L), null)));
    }

    @Test
    void reorderWithForeignPrincipalThrowsBadRequest() {
        Imagen una = imagen(1L, 0, true);
        Imagen dos = imagen(2L, 1, false);
        stubPerfume(perfumeConImagenes(una, dos));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(una, dos));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 2L), 99L)));
    }

    @Test
    void reorderOnPerfumeWithoutImagesThrowsBadRequest() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L), null)));
    }

    @Test
    void reorderMissingPerfumeThrowsNotFound() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L), null)));
    }

    @Test
    void listReturnsImagesOrdered() {
        // list() lee las imágenes del agregado, no de imagenRepository.
        stubPerfume(perfumeConImagenes(imagen(1L, 0, true), imagen(2L, 1, false)));

        List<ImagenResponse> responses = service.list(PERFUME_ID);

        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).id());
        assertTrue(responses.get(0).principal());
        assertEquals(2L, responses.get(1).id());
        assertFalse(responses.get(1).principal());
    }

    @Test
    void listMissingPerfumeThrowsNotFound() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.list(PERFUME_ID));
    }

    @Test
    void uploadMissingFilesParameterIsRejectedBeforeAnyWork() {
        stubPerfumeExists();

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, null));
        verify(imageStorage, never()).upload(any());
        verify(imageStorage, never()).delete(anyString());
    }
}
