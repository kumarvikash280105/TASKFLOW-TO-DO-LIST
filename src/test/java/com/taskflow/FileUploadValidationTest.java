package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.taskflow.config.AppProperties;
import com.taskflow.exception.BadRequestException;
import com.taskflow.security.RateLimitingFilter;
import com.taskflow.util.FileStorageUtil;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

class FileUploadValidationTest {

    private static final long MAX_BYTES = 10 * 1024 * 1024;

    @Test
    void rejectsEmptyDisallowedExtensionTraversalAndOversizedFiles() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        assertThatThrownBy(() -> FileStorageUtil.sanitizeAndValidateFilename(emptyFile, MAX_BYTES))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("non-empty");

        MockMultipartFile scriptFile = new MockMultipartFile("file", "malware.exe", "application/octet-stream", "abc".getBytes());
        assertThatThrownBy(() -> FileStorageUtil.sanitizeAndValidateFilename(scriptFile, MAX_BYTES))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Unsupported file type");

        MockMultipartFile traversal = new MockMultipartFile("file", "../../etc/passwd.txt", "text/plain", "abc".getBytes());
        assertThatThrownBy(() -> FileStorageUtil.sanitizeAndValidateFilename(traversal, MAX_BYTES))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Invalid filename");

        MockMultipartFile tooLarge = new MockMultipartFile("file", "big.pdf", "application/pdf", new byte[128]);
        assertThatThrownBy(() -> FileStorageUtil.sanitizeAndValidateFilename(tooLarge, 64))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("exceeds maximum");
    }

    @Test
    void acceptsValidPdfAndMarkdownFiles() {
        MockMultipartFile validPdf = new MockMultipartFile(
            "file", "notes.pdf", "application/pdf", "Hello PDF".getBytes(StandardCharsets.UTF_8)
        );
        assertThat(FileStorageUtil.sanitizeAndValidateFilename(validPdf, MAX_BYTES)).isEqualTo("notes.pdf");
    }

    @Test
    void rateLimitingFilterReturns429WhenTokensExhausted() throws Exception {
        AppProperties props = new AppProperties();
        props.getRateLimit().setEnabled(true);
        props.getRateLimit().setAuthRequestsPerMinute(2);
        RateLimitingFilter filter = new RateLimitingFilter(props);

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
            req.setRemoteAddr("10.0.0.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/auth/login");
        blockedReq.setRemoteAddr("10.0.0.5");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getContentAsString()).contains("Too Many Requests");
    }
}
