package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;
import org.flowengine.system.service.ISysDesignTemplateService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 20260326-陈伟华-设计器静态资源兼容控制器
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignStaticController", name = "设计器静态资源兼容API")
@RestController
@RequestMapping("/api/design")
public class DesignStaticController {

    private final ISysDesignTemplateService templateService;

    @Operation(summary = "模板详情页列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/template/detail/pages")
    @SaCheckLogin
    public R<Map<String, Object>> getDetailPages(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        R<List<SysDesignTemplateVo>> publicResult = templateService.getPublicTemplates();
        List<SysDesignTemplateVo> allTemplates = publicResult != null && publicResult.getData() != null
            ? publicResult.getData() : new ArrayList<>();
        if (category != null && !category.isBlank() && !"all".equalsIgnoreCase(category)) {
            allTemplates = allTemplates.stream()
                .filter(t -> category.equals(t.getCategory()))
                .toList();
        }
        int total = allTemplates.size();
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<SysDesignTemplateVo> page = fromIndex < total
            ? allTemplates.subList(fromIndex, toIndex)
            : new ArrayList<>();
        List<Map<String, Object>> records = new ArrayList<>();
        for (SysDesignTemplateVo t : page) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", t.getId());
            item.put("name", t.getName());
            item.put("description", t.getDescription());
            item.put("preview", t.getPreview());
            item.put("category", t.getCategory());
            item.put("createTime", t.getCreateTime());
            item.put("createBy", t.getUserId());
            records.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("records", records);
        return R.ok(result);
    }

    @Operation(summary = "获取模板数据", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/template/data/{pk}")
    @SaCheckLogin
    public R<Map<String, Object>> getTemplateData(@PathVariable("pk") Long pk) {
        R<SysDesignTemplateVo> voResult = templateService.getById(String.valueOf(pk));
        if (voResult == null || voResult.getData() == null) {
            return R.fail("模板不存在");
        }
        SysDesignTemplateVo vo = voResult.getData();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", vo.getId());
        data.put("name", vo.getName());
        data.put("description", vo.getDescription());
        data.put("preview", vo.getPreview());
        data.put("data", vo.getData());
        data.put("category", vo.getCategory());
        data.put("isPublic", vo.getIsPublic());
        data.put("createTime", vo.getCreateTime());
        data.put("createBy", vo.getUserId());
        return R.ok(data);
    }

    @Operation(summary = "字体信息", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/font/info")
    @SaCheckLogin
    public R<Map<String, Object>> getFontInfo(@RequestParam(required = false) String keyword) {
        List<Map<String, Object>> fonts = new ArrayList<>();
        String[] fontFamilies = {
            "思源黑体, Source Han Sans, Noto Sans CJK SC, sans-serif",
            "思源宋体, Source Han Serif, Noto Serif CJK SC, serif",
            "阿里巴巴普惠体, Alibaba PuHuiTi, sans-serif",
            "站酷高端黑, ZCOOL QingKe HuangYou, sans-serif",
            "站酷快乐体, ZCOOL KuaiLe, sans-serif",
            "鸿蒙黑体, HarmonyOS Sans, sans-serif",
            "HarmonyOS Sans SC",
            "PingFang SC",
            "Microsoft YaHei",
            "SimHei",
            "Arial",
            "Helvetica",
            "Georgia",
            "Times New Roman",
            "Courier New",
            "Consolas"
        };
        for (String family : fontFamilies) {
            if (keyword == null || keyword.isBlank() || family.toLowerCase().contains(keyword.toLowerCase())) {
                Map<String, Object> font = new LinkedHashMap<>();
                font.put("name", family.split(",")[0].trim());
                font.put("family", family);
                fonts.add(font);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", fonts.size());
        result.put("fonts", fonts);
        return R.ok(result);
    }

    @Operation(summary = "图片分页", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/image/page")
    @SaCheckLogin
    public R<Map<String, Object>> getImagePages(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        List<Map<String, Object>> images = buildSampleImages("image");
        List<Map<String, Object>> filtered = category != null && !category.isBlank() && !"all".equalsIgnoreCase(category)
            ? images.stream().filter(m -> category.equals(m.get("category"))).toList()
            : images;
        int total = filtered.size();
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, total);
        List<Map<String, Object>> page = from < total ? filtered.subList(from, to) : new ArrayList<>();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("records", page);
        return R.ok(result);
    }

    @Operation(summary = "图片分类", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/image/category")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getImageCategory() {
        List<Map<String, Object>> categories = new ArrayList<>();
        String[] cats = {"背景", "图标", "装饰", "人物", "风景", "科技", "商务"};
        for (int i = 0; i < cats.length; i++) {
            Map<String, Object> cat = new LinkedHashMap<>();
            cat.put("id", i + 1);
            cat.put("name", cats[i]);
            cat.put("type", "image");
            categories.add(cat);
        }
        return R.ok(categories);
    }

    @Operation(summary = "插画分页", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/illustration/page")
    @SaCheckLogin
    public R<Map<String, Object>> getIllustrationPages(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        List<Map<String, Object>> images = buildSampleImages("illustration");
        List<Map<String, Object>> filtered = category != null && !category.isBlank() && !"all".equalsIgnoreCase(category)
            ? images.stream().filter(m -> category.equals(m.get("category"))).toList()
            : images;
        int total = filtered.size();
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, total);
        List<Map<String, Object>> page = from < total ? filtered.subList(from, to) : new ArrayList<>();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("records", page);
        return R.ok(result);
    }

    @Operation(summary = "插画分类", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/illustration/category")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getIllustrationCategory() {
        List<Map<String, Object>> categories = new ArrayList<>();
        String[] cats = {"扁平插画", "手绘插画", "科技插画", "商务插画", "节庆插画", "教育插画"};
        for (int i = 0; i < cats.length; i++) {
            Map<String, Object> cat = new LinkedHashMap<>();
            cat.put("id", i + 1);
            cat.put("name", cats[i]);
            cat.put("type", "illustration");
            categories.add(cat);
        }
        return R.ok(categories);
    }

    private List<Map<String, Object>> buildSampleImages(String type) {
        List<Map<String, Object>> images = new ArrayList<>();
        String[] categories = type.equals("image")
            ? new String[]{"背景", "图标", "装饰", "人物"}
            : new String[]{"扁平插画", "科技插画", "商务插画"};
        for (int i = 1; i <= 20; i++) {
            Map<String, Object> img = new LinkedHashMap<>();
            img.put("id", i);
            img.put("name", type + "-" + i);
            img.put("category", categories[i % categories.length]);
            img.put("url", "https://picsum.photos/seed/" + type + i + "/800/600");
            img.put("thumbnail", "https://picsum.photos/seed/" + type + i + "/200/150");
            img.put("width", 800);
            img.put("height", 600);
            images.add(img);
        }
        return images;
    }
}
