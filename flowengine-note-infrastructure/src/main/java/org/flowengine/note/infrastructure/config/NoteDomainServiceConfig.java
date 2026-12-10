package org.flowengine.note.infrastructure.config;

import org.flowengine.note.domain.model.note.repository.NoteAuthRepository;
import org.flowengine.note.domain.model.note.repository.NoteLabelRepository;
import org.flowengine.note.domain.model.note.repository.NoteRecordRepository;
import org.flowengine.note.domain.model.note.repository.NoteShareRepository;
import org.flowengine.note.domain.model.note.repository.NoteTotalRepository;
import org.flowengine.note.domain.service.NoteDomainService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 笔记领域服务装配。
 *
 * <p>领域层按 ADR-0006 不带 Spring stereotype， bean 由基础设施侧声明。
 * 构造参数顺序与 NoteDomainService 的 final 字段顺序一致（原 @RequiredArgsConstructor 语义）。
 */
@Configuration
public class NoteDomainServiceConfig {

    @Bean
    public NoteDomainService noteDomainService(
            NoteTotalRepository noteTotalRepository,
            NoteLabelRepository noteLabelRepository,
            NoteShareRepository noteShareRepository,
            NoteAuthRepository noteAuthRepository,
            NoteRecordRepository noteRecordRepository) {
        return new NoteDomainService(
                noteTotalRepository,
                noteLabelRepository,
                noteShareRepository,
                noteAuthRepository,
                noteRecordRepository);
    }
}