package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.core.domain.HolidaysOrderDocument;
import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.mapper.HolidaysOrderDocumentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.manager.service.IHolidaysOrderDocumentService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.system.domain.SysOssExt;
import org.dromara.system.domain.vo.SysOssVo;
import org.dromara.system.service.ISysOssService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RequiredArgsConstructor
@Service
public class HolidaysOrderDocumentServiceImpl implements IHolidaysOrderDocumentService {

    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderDocumentMapper documentMapper;
    private final ISysOssService sysOssService;

    @Override
    public HolidaysOrderDocumentVo upload(Long orderId, MultipartFile file, String label, String documentType) {
        requireOrder(orderId);
        if (file == null || file.isEmpty()) {
            throw new ServiceException("A file is required");
        }
        SysOssExt ext = new SysOssExt();
        ext.setBizType("order-document");
        ext.setRefType("holidays_order");
        ext.setRefId(String.valueOf(orderId));
        ext.setRemark(StringUtils.blankToDefault(label, "Order document"));
        SysOssVo uploaded = sysOssService.upload(file, ext);
        if (uploaded == null || uploaded.getOssId() == null) {
            throw new ServiceException("Upload failed");
        }
        HolidaysOrderDocument document = new HolidaysOrderDocument();
        document.setOrderId(orderId);
        document.setOssId(uploaded.getOssId());
        document.setLabel(StringUtils.trim(label));
        document.setDocumentType(StringUtils.trim(documentType));
        documentMapper.insert(document);
        return documentMapper.selectVoById(document.getId());
    }

    @Override
    public List<HolidaysOrderDocumentVo> list(Long orderId) {
        requireOrder(orderId);
        return documentMapper.lambda()
            .eq(HolidaysOrderDocument::getOrderId, orderId)
            .orderByDesc(HolidaysOrderDocument::getCreateTime)
            .voList();
    }

    @Override
    public void remove(Long orderId, Long documentId) {
        requireOrder(orderId);
        HolidaysOrderDocumentVo document = documentMapper.lambda()
            .eq(HolidaysOrderDocument::getId, documentId)
            .eq(HolidaysOrderDocument::getOrderId, orderId)
            .voOne();
        if (document == null) {
            throw new ServiceException("Document not found");
        }
        int rows = documentMapper.lambda()
            .eq(HolidaysOrderDocument::getId, documentId)
            .eq(HolidaysOrderDocument::getOrderId, orderId)
            .deleteCount();
        if (rows != 1) {
            throw new ServiceException("Document not found");
        }
        if (document.getOssId() != null) {
            sysOssService.deleteWithValidByIds(List.of(document.getOssId()), true);
        }
    }

    private void requireOrder(Long orderId) {
        if (orderMapper.selectById(orderId) == null) {
            throw new ServiceException("Order not found");
        }
    }
}
