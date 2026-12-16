package com.boxhilltravel.customer.service;

import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.customer.domain.bo.CreateOrderBo;
import com.boxhilltravel.customer.domain.bo.CustomerTravelerPassportBo;
import com.boxhilltravel.customer.domain.vo.HolidaysOrderReceiptVo;
import com.boxhilltravel.customer.domain.vo.OrderListItemVo;
import com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;

import java.util.List;

/**
 * Customer order service.
 */
public interface ICustomerOrderService {

    HolidaysOrderVo create(CreateOrderBo bo);

    HolidaysOrderVo queryById(Long id);

    /** Adds or corrects one traveller's passport details on the signed-in customer's own
     * booking, after it was left incomplete at checkout (#55). */
    Boolean updateTravelerPassport(Long id, Long travelerId, CustomerTravelerPassportBo bo);

    PaymentCheckoutVo pay(Long id);

    PageResult<OrderListItemVo> queryMyOrders(PageQuery pageQuery, Integer status);

    List<HolidaysOrderDocumentVo> listDocuments(Long id);

    HolidaysOrderReceiptVo receipt(Long id);

}
