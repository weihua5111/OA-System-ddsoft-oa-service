package org.flowengine.filemanager.application.filemanager.service.office;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 20261025-chenweihua：OnlyOffice 文档回源读取服务。
 *
 * <p><b>职责</b>：把「DS 回源要拿到哪个文件的哪个版本」这件事收口到一处 ——
 * 验签、按 fileId 定位文件、解析物理路径、确认文件真的在。</p>
 *
 * <p><b>为什么按 fileId 而不是按路径</b>：路径在不同部署环境形态不同（本地磁盘是绝对路径、
 * 对象存储是对象键），拿路径当签名对象与 URL 参数，等于把部署形态泄漏进协议。
 * fileId 是雪花 ID，天然不含路径分隔符，既没有路径穿越面，也让签名与部署解耦。</p>
 *
 * <p><b>为什么物理路径交给 FileStorage 解析</b>：本地磁盘与对象存储的定位规则不同，
 * 已有 {@link FileStorage#resolvePhysicalPath} 统一了两者。本类不自己拼路径，
 * 避免再出现第二套「文件在哪」的判断口径。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OfficeDocumentFileService {

    /**
     * 20261025-chenweihua：签名 subject 前缀。与校验侧共用同一常量语义，
     * 避免两个类各写一个前缀导致验签恒失败。
     */
    private static final String SIGN_SUBJECT_PREFIX = "fileId:";

    private final FileManagerRepository fileManagerRepository;
    private final FileStorage fileStorage;
    private final OfficeDownloadSigner downloadSigner;
    private final OnlyOfficeProperties properties;

    /**
     * 20261025-chenweihua：解析 DS 回源时应当读取的文件物理路径。
     *
     * @param fileId  文件 ID
     * @param sign    请求携带的签名
     * @param expires 签名过期时间戳（秒）
     * @return 文件物理路径
     * @throws ServiceException 签名无效、文件不存在或文件已不在磁盘上
     */
    public String resolveDocumentPath(Long fileId, String sign, Long expires) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        String subject = SIGN_SUBJECT_PREFIX + fileId;
        if (!downloadSigner.verify(subject, sign, expires)) {
            // 验签失败不区分「签名错」与「过期」，避免给攻击者区分信息
            log.warn("[OnlyOffice] 文档回源签名校验失败: fileId={}", fileId);
            throw new ServiceException("下载签名无效或已过期");
        }
        return resolvePhysicalPath(fileId);
    }

    /**
     * 20261025-chenweihua：按文件 ID 解析物理路径（不做鉴权，仅定位）。
     *
     * <p>供编辑器配置与回调落盘共用：两处都必须落到<b>同一个物理文件</b>上，
     * 否则会出现「DS 改的是 A、落盘写到 B」这种错位。</p>
     *
     * @param fileId 文件 ID
     * @return 文件物理路径
     * @throws ServiceException 文件不存在或物理文件已不在
     */
    public String resolvePhysicalPath(Long fileId) {
        Optional<FileLibrary> fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            log.warn("[OnlyOffice] 目标文件不存在: fileId={}", fileId);
            throw new ServiceException("文件不存在");
        }
        FileLibrary file = fileOpt.get();

        String physicalPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
        if (physicalPath == null) {
            log.warn("[OnlyOffice] 未解析到物理文件: fileId={}, filePath={}, fileHref={}",
                    fileId, file.getFilePath(), file.getFileHref());
            throw new ServiceException("文件不存在");
        }
        if (!fileStorage.isFile(physicalPath)) {
            log.warn("[OnlyOffice] 物理文件不是普通文件: fileId={}, path={}", fileId, physicalPath);
            throw new ServiceException("文件不存在");
        }
        return physicalPath;
    }

    /**
     * 20261025-chenweihua：生成某个文件的回源 URL（含签名），供编辑器配置里的 document.url 使用。
     *
     * <p>签名有效期取配置项 {@code flowengine.onlyoffice.download-sign-expire-seconds}。
     * 取值不需要很长：DS 拉文档发生在用户打开编辑器的那一刻，
     * 过期后重新打开会重新签发；但也不能太短，否则 DS 排队转换时可能就已过期。</p>
     *
     * @param fileId 文件 ID
     * @return 完整回源 URL；基础地址未配置时返回 null
     */
    public String buildDocumentUrl(Long fileId) {
        String baseUrl = properties.getFileDownloadUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            log.warn("[OnlyOffice] flowengine.onlyoffice.file-download-url 未配置，无法生成回源地址: fileId={}", fileId);
            return null;
        }
        long expires = System.currentTimeMillis() / 1000 + properties.getDownloadSignExpireSeconds();
        String subject = SIGN_SUBJECT_PREFIX + fileId;
        String sign = downloadSigner.sign(subject, expires);
        if (sign == null) {
            return null;
        }
        StringBuilder url = new StringBuilder(baseUrl);
        url.append(baseUrl.contains("?") ? '&' : '?');
        url.append("fileId=").append(fileId);
        url.append("&sign=").append(sign);
        url.append("&expires=").append(expires);
        return url.toString();
    }
}
