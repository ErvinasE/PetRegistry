package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.ProviderComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProviderCommentRepository extends JpaRepository<ProviderComment, Integer> {

    List<ProviderComment> findByCaretakerIdOrderByCreatedAtAscIdAsc(Integer caretakerId);

    List<ProviderComment> findByCompanyIdOrderByCreatedAtAscIdAsc(Integer companyId);

    boolean existsByParentId(Integer parentId);
}
