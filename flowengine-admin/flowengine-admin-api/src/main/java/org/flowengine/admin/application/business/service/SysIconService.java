package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysIcon;
import org.flowengine.admin.domain.model.business.entity.SysIconCollection;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SysIconService {

    List<SysIcon> listAll();

    List<SysIcon> listSystemIcons();

    List<SysIcon> listByOperation(String operation);

    List<SysIcon> listMyCollection(Long userId);

    SysIcon getById(Long id);

    boolean save(SysIcon icon);

    boolean deleteById(Long id);

    boolean addCollection(Long userId, String userName, Long iconId);

    boolean removeCollection(Long userId, Long iconId);

    List<String> listCategories();

    SysIcon uploadIcon(MultipartFile file, Long userId, String userName, String category);
}
