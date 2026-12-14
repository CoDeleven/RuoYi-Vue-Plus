package com.boxhilltravel.manager.service;

import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IHolidaysOrderDocumentService {

    HolidaysOrderDocumentVo upload(Long orderId, MultipartFile file, String label, String documentType);

    List<HolidaysOrderDocumentVo> list(Long orderId);

    void remove(Long orderId, Long documentId);

}
