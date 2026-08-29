package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.tool.domain.model.tool.entity.ToolQrcode;
import org.flowengine.tool.infrastructure.tool.mapper.ToolQrcodeMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;

/**
 * 20260329-陈伟华-二维码应用服务
 * 迁移自 jeespring-framework/qrcode/
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ToolQrcodeApplicationService {

    private final ToolQrcodeMapper qrcodeMapper;

    public List<ToolQrcode> list(String name) {
        LambdaQueryWrapper<ToolQrcode> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(ToolQrcode::getName, name);
        }
        w.orderByDesc(ToolQrcode::getCreateTime);
        return qrcodeMapper.selectList(w);
    }

    public ToolQrcode getById(String id) {
        return qrcodeMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolQrcode save(ToolQrcode qrcode, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (qrcode.getId() == null || qrcode.getId().isBlank()) {
            qrcode.setCreateBy(userId);
            qrcode.setCreateTime(now);
            qrcode.setUpdateBy(userId);
            qrcode.setUpdateTime(now);
            if (qrcode.getDelFlag() == null) {
                qrcode.setDelFlag("0");
            }
            if (qrcode.getVisitCount() == null) {
                qrcode.setVisitCount(0);
            }
            qrcodeMapper.insert(qrcode);
        } else {
            qrcode.setUpdateBy(userId);
            qrcode.setUpdateTime(now);
            qrcodeMapper.updateById(qrcode);
        }
        return qrcode;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return qrcodeMapper.deleteById(id) > 0;
    }

    public String generateQrcode(String content, int width, int height) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = new java.util.HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            var bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, width, height, hints);

            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    image.setRGB(x, y, bitMatrix.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            log.error("生成二维码失败", e);
            throw new ServiceException("生成二维码失败: " + e.getMessage());
        }
    }
}
