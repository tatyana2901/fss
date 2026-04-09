package com.fss.fss.service;

import com.fss.fss.entity.FileMeta;
import com.fss.fss.repository.FileMetaRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FileService {

    private final FileMetaRepository fileMetaRepository;

    @Value("${file.upload-dir}")
    private String uploadDirPath;

    private Path uploadDir;

    @PostConstruct
    public void init() {
        uploadDir = Paths.get(uploadDirPath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(uploadDir);
        } catch (IOException e) {
            throw new RuntimeException("Не удалось создать директорию для загрузки файлов", e);
        }
    }

    public List<FileMeta> getAllFiles() {
        return fileMetaRepository.findAll();
    }

    @Transactional
    public void uploadFiles(List<MultipartFile> files) {
        List<FileMeta> fileMetasToSave = new ArrayList<>();

        for (MultipartFile file : files) {
            if (file.isEmpty()) continue;

            String originalName = file.getOriginalFilename();

            String storedFileName = UUID.randomUUID().toString();
            if (originalName != null && originalName.contains(".")) {
                storedFileName = storedFileName + originalName.substring(originalName.lastIndexOf("."));
            }

            Path targetPath = uploadDir.resolve(storedFileName);

            try (InputStream is = file.getInputStream()) {
                Files.copy(is, targetPath);
            } catch (FileAlreadyExistsException e) {
                throw new RuntimeException("Файл уже существует: " + storedFileName, e);
            } catch (IOException e) {
                throw new RuntimeException("Ошибка сохранения файла: " + originalName, e);
            }

            FileMeta fileMeta = new FileMeta();
            fileMeta.setOriginalFileName(originalName);
            fileMeta.setStoredFileName(storedFileName);
            fileMeta.setFileSize(file.getSize());
            fileMeta.setMimeType(file.getContentType());
            fileMeta.setUploadDate(Instant.now());

            fileMetasToSave.add(fileMeta);
        }
        if (!fileMetasToSave.isEmpty()) {
            fileMetaRepository.saveAll(fileMetasToSave);
        }
    }

    @Transactional
    public Map<Long, String> deleteFiles(List<Long> ids) {
        Map<Long, String> results = new HashMap<>();
        List<Long> successIds = new ArrayList<>();

        Map<Long, FileMeta> existing = fileMetaRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(FileMeta::getId, f -> f));

        for (Long id : ids) {
            FileMeta meta = existing.get(id);
            if (meta == null) {
                results.put(id, "Файл не найден в БД");
                continue;
            }

            try {
                Path path = uploadDir.resolve(meta.getStoredFileName());
                if (Files.deleteIfExists(path)) {
                    successIds.add(id);
                    results.put(id, "Успешно удалён");
                } else {
                    results.put(id, "Отсутствует на диске");
                }
            } catch (IOException e) {
                results.put(id, "Ошибка файловой системы");
            }
        }

        if (!successIds.isEmpty()) {
            fileMetaRepository.deleteAllByIdInBatch(successIds);
        }
        return results;
    }

    public FileMeta findMetaById(Long id) {
        return fileMetaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Файл не найден в базе данных"));
    }

    public Path resolveFilePath(FileMeta meta) {
        Path filePath = uploadDir.resolve(meta.getStoredFileName());
        if (!Files.exists(filePath)) {
            throw new RuntimeException("Файл не найден на сервере");
        }
        return filePath;
    }
}
