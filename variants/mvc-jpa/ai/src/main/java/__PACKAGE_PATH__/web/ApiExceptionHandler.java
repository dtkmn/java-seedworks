package __PACKAGE_NAME__.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler extends BaseApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Override
    protected void logUnexpectedException(Exception exception, HttpServletRequest request) {
        log.error("Unhandled request failure of type={}", exception.getClass().getSimpleName());
    }
}
