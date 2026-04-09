package com.fss.fss.controller;

import com.fss.fss.entity.FileMeta;
import com.fss.fss.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

@Controller
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("files", fileService.getAllFiles());
        return "files";
    }

    @PostMapping("/upload")
    public String uploadFiles(@RequestParam("files") List<MultipartFile> files, RedirectAttributes att) {
        try {
            fileService.uploadFiles(files);
            att.addFlashAttribute("success", "Файлы загружены.");
        } catch (RuntimeException e) {
            att.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/api/files";
    }

    @PostMapping("/delete")
    public String deleteFiles(@RequestParam(name = "ids", required = false) List<Long> ids, RedirectAttributes att) {
        if (ids == null || ids.isEmpty()) {
            att.addFlashAttribute("error", "Файлы для удаления не выбраны.");
            return "redirect:/api/files";
        }
        att.addFlashAttribute("deleteResult", fileService.deleteFiles(ids));
        return "redirect:/api/files";
    }

    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long id) {
        FileMeta meta = fileService.findMetaById(id);
        Path filePath = fileService.resolveFilePath(meta);

        Resource resource = new FileSystemResource(filePath);
        String encodedFileName = URLEncoder.encode(meta.getOriginalFileName(), StandardCharsets.UTF_8)
                .replaceAll("\\+", "%20");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encodedFileName)
                .body(resource);

    }
}
