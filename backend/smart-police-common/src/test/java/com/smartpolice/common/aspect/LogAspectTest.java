package com.smartpolice.common.aspect;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.domain.OperLogCollector;
import com.smartpolice.common.domain.OperLogEvent;
import com.smartpolice.common.enums.BusinessType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 操作审计切面测试：验证 @Log 注解能被切面正确绑定并采集事件。
 * <p>此前切点表达式写成 @annotation(log) 而形参名是 logAnnotation，导致切面完全不生效，
 * 该测试用 AspectJProxyFactory 直接驱动切面，避免依赖应用重启即可回归。</p>
 */
class LogAspectTest {

    public static class DemoService {

        @Log(title = "测试模块", businessType = BusinessType.UPDATE)
        public String work(String phone) {
            return phone;
        }

        public String unannotated(String phone) {
            return phone;
        }
    }

    @Test
    @DisplayName("@Log 标注的方法应被切面拦截并采集审计事件，参数中的手机号需脱敏")
    void shouldCollectOperLogForAnnotatedMethod() {
        List<OperLogEvent> events = new ArrayList<>();
        OperLogCollector collector = events::add;
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("operLogCollector", collector);
        ObjectProvider<OperLogCollector> provider = beanFactory.getBeanProvider(OperLogCollector.class);

        LogAspect aspect = new LogAspect(provider);
        AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new DemoService());
        proxyFactory.addAspect(aspect);
        DemoService proxy = proxyFactory.getProxy();

        proxy.work("13812345678");

        assertThat(events).hasSize(1);
        OperLogEvent event = events.get(0);
        assertThat(event.getModule()).isEqualTo("测试模块");
        assertThat(event.getBusinessType()).isEqualTo("UPDATE");
        assertThat(event.getStatus()).isEqualTo("0");
        assertThat(event.getOperParam()).contains("138****5678").doesNotContain("13812345678");
    }

    @Test
    @DisplayName("未标注 @Log 的方法不应被拦截")
    void shouldNotCollectForUnannotatedMethod() {
        List<OperLogEvent> events = new ArrayList<>();
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("operLogCollector", (OperLogCollector) events::add);
        LogAspect aspect = new LogAspect(beanFactory.getBeanProvider(OperLogCollector.class));
        AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new DemoService());
        proxyFactory.addAspect(aspect);
        DemoService proxy = proxyFactory.getProxy();

        proxy.unannotated("13812345678");

        assertThat(events).isEmpty();
    }
}
