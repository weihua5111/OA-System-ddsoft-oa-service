package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.query.ControlQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.CountGroup;

import java.util.List;

/**
 * 控制库仓储端口。
 */
public interface ControlRepository {

    PageData<Control> page(ControlQuery query);

    Control findById(String id);

    Control findByCode(String code);

    void insert(Control control);

    void update(Control control);

    void softDelete(String id);

    long countAll();

    long countKey();

    long countTested();

    long countEffective();

    List<CountGroup> countByMode();

    List<CountGroup> countByEffectiveness();

    List<Control> listOptions();
}