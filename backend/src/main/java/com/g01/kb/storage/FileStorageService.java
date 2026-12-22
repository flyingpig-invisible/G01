package com.g01.kb.storage;

import com.g01.kb.common.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 本地文件存储：文件写入 uploadDir，返回相对路径存库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final Set<String> ALLOWED = Set.of("md", "markdown", "txt", "pdf", "docx");

    private final StorageProperties properties;

    public Path resolve(String relativePath) {
        Path root = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("非法的文件路径");
        }
        return target;
    }

    /**
     * 保存文件，返回相对路径（按日期分目录，文件名用 UUID）
     */
    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String originalName = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String ext = extensionOf(originalName);
        if (!ALLOWED.contains(ext)) {
            throw new BusinessException("仅支持 md、txt、pdf、docx 格式");
        }
        long maxBytes = properties.getMaxFileSizeMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("文件大小不能超过 " + properties.getMaxFileSizeMb() + "MB");
        }
        String relative = "kb-" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (IOException e) {
            log.error("文件保存失败: {}", originalName, e);
            throw new BusinessException("文件保存失败");
        }
        log.info("文件已保存, original={}, stored={}", originalName, relative);
        return new StoredFile(relative, originalName, file.getSize());
    }

    /**
     * 计算文件内容的 SHA-256（十六进制小写），用于上传去重
     */
    public String sha256(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new BusinessException("文件校验值计算失败");
        }
    }

    public void delete(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (Exception e) {
            log.warn("文件删除失败: {}", relativePath);
        }
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(String relativePath, String originalName, long size) {
    }
}