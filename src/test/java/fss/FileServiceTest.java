package com.fss.fss;

import com.fss.fss.entity.FileMeta;
import com.fss.fss.repository.FileMetaRepository;
import com.fss.fss.service.FileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FileServiceTest {
    @Mock
    private FileMetaRepository fileMetaRepository;

    @InjectMocks
    private FileService fileService;

    private final String testUploadDir = "/tmp/test-uploads";
    private final Path testUploadPath = Paths.get(testUploadDir);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(fileService, "uploadDir", testUploadPath);
        ReflectionTestUtils.setField(fileService, "uploadDirPath", testUploadDir);
    }

    private FileMeta createFileMeta(Long id, String originalFileName) {
        FileMeta meta = new FileMeta();
        meta.setId(id);
        meta.setOriginalFileName(originalFileName);
        meta.setStoredFileName(UUID.randomUUID() +
                (originalFileName.contains(".") ?
                        originalFileName.substring(originalFileName.lastIndexOf(".")) : ""));
        meta.setFileSize(1024L);
        meta.setMimeType("application/octet-stream");
        meta.setUploadDate(Instant.now());
        return meta;
    }

    @Test
    void getAllFiles_shouldReturnListOfFileMetas() {
        List<FileMeta> expectedFiles = List.of(
                createFileMeta(1L, "file1.txt"),
                createFileMeta(2L, "file2.pdf")
        );
        when(fileMetaRepository.findAll()).thenReturn(expectedFiles);

        List<FileMeta> result = fileService.getAllFiles();

        assertEquals(expectedFiles, result);
    }

    @Test
    void getAllFiles_shouldReturnEmptyList_whenNoFiles() {
        when(fileMetaRepository.findAll()).thenReturn(Collections.emptyList());

        List<FileMeta> result = fileService.getAllFiles();

        assertTrue(result.isEmpty());
    }

    @Test
    void uploadFiles_shouldSaveValidFiles() {
        MockMultipartFile file1 = new MockMultipartFile(
                "file", "document.pdf", "application/pdf", "content1".getBytes()
        );
        MockMultipartFile file2 = new MockMultipartFile(
                "file", "image.jpg", "image/jpeg", "content2".getBytes()
        );
        List<MultipartFile> files = List.of(file1, file2);

        try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.createDirectories(any(Path.class))).thenReturn(testUploadPath);
            filesMock.when(() -> Files.copy(any(InputStream.class), any(Path.class), any(CopyOption.class)))
                    .thenReturn(1L);

            fileService.uploadFiles(files);

            ArgumentCaptor<List<FileMeta>> captor = ArgumentCaptor.forClass(List.class);
            verify(fileMetaRepository).saveAll(captor.capture());


            List<FileMeta> savedMetas = captor.getValue();
            assertEquals(2, savedMetas.size());

            for (FileMeta meta : savedMetas) {
                assertNotNull(meta.getStoredFileName());
                assertNotNull(meta.getUploadDate());
                assertTrue(meta.getFileSize() > 0);
            }
        }
    }

    @Test
    void uploadFiles_shouldThrowException_whenIoError() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "test.txt", "text/plain", "content".getBytes()
        );

        try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.createDirectories(any(Path.class))).thenReturn(testUploadPath);

            filesMock.when(() -> Files.copy(
                    any(InputStream.class),
                    any(Path.class),
                    any(CopyOption[].class)
            )).thenThrow(new IOException("Disk error"));

            RuntimeException exception = assertThrows(RuntimeException.class, () ->
                    fileService.uploadFiles(List.of(file)));

            assertTrue(exception.getMessage().contains("Ошибка сохранения файла"));
        }
    }

    @Test
    void deleteFiles_shouldDeleteSuccessfully() throws IOException {
        List<Long> ids = List.of(1L, 2L);
        FileMeta meta1 = createFileMeta(1L, "file1.txt");
        meta1.setStoredFileName("uuid1.txt");
        FileMeta meta2 = createFileMeta(2L, "file2.pdf");
        meta2.setStoredFileName("uuid2.pdf");

        when(fileMetaRepository.findAllById(ids)).thenReturn(List.of(meta1, meta2));

        try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.deleteIfExists(any(Path.class))).thenReturn(true);

            Map<Long, String> result = fileService.deleteFiles(ids);

            assertEquals("Успешно удалён", result.get(1L));
            assertEquals("Успешно удалён", result.get(2L));
        }
    }

    @Test
    void deleteFiles_shouldReturnNotFound_whenIdNotInDatabase() {
        List<Long> ids = List.of(999L);
        when(fileMetaRepository.findAllById(ids)).thenReturn(Collections.emptyList());

        Map<Long, String> result = fileService.deleteFiles(ids);

        assertEquals("Файл не найден в БД", result.get(999L));
    }

    @Test
    @DisplayName("findMetaById - возвращает файл по существующему ID")
    void findMetaById_shouldReturnFileMeta_whenExists() {

        Long id = 1L;
        FileMeta expected = createFileMeta(id, "found.txt");
        when(fileMetaRepository.findById(id)).thenReturn(Optional.of(expected));

        FileMeta result = fileService.findMetaById(id);

        assertEquals(expected, result);
    }

    @Test
    void findMetaById_shouldThrowException_whenNotFound() {
        Long id = 999L;
        when(fileMetaRepository.findById(id)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(RuntimeException.class, () ->
                fileService.findMetaById(id));

        assertEquals("Файл не найден в базе данных", exception.getMessage());
    }


    @Test
    void resolveFilePath_shouldReturnPath_whenFileExists() {

        FileMeta meta = createFileMeta(1L, "existing.txt");
        meta.setStoredFileName("uuid_existing.txt");
        Path expectedPath = testUploadPath.resolve("uuid_existing.txt");

        try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.exists(expectedPath)).thenReturn(true);

            Path result = fileService.resolveFilePath(meta);

            assertEquals(expectedPath, result);
        }
    }

}





