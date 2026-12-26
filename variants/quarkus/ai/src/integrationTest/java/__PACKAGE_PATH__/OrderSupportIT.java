package __PACKAGE_NAME__;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusIntegrationTest;

@QuarkusIntegrationTest
@QuarkusTestResource(value = OllamaFixture.class, restrictToAnnotatedClass = true)
public class OrderSupportIT extends OrderSupportTest {
}
