package com.toma.ai.rag;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import com.toma.ai.rag.repository.DocumentRegistry;

@SpringBootTest(properties = "rag.health.timeout-millis=100")
@AutoConfigureMockMvc
@DisplayName("RAG 공통 API 테스트")
class RagApiTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private DocumentRegistry documentRegistry;

	@BeforeEach
	void setUp() {
		documentRegistry.clear();
	}

	@Test
	@DisplayName("PDF 파일을 업로드하면 선택한 RAG 엔진으로 문서를 등록한다")
	void uploadPdfRegistersDocument() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"guide.pdf",
				MediaType.APPLICATION_PDF_VALUE,
				"fake pdf content".getBytes()
		);

		mockMvc.perform(multipart("/api/documents/pdf")
						.file(file)
						.param("engine", "spring-ai"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id", notNullValue()))
				.andExpect(jsonPath("$.name").value("guide.pdf"))
				.andExpect(jsonPath("$.kind").value("PDF"))
				.andExpect(jsonPath("$.engine").value("spring-ai"))
				.andExpect(jsonPath("$.status").value("REGISTERED"));
	}

	@Test
	@DisplayName("빈 PDF 파일을 업로드하면 400 오류를 반환한다")
	void uploadPdfRejectsEmptyFile() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"empty.pdf",
				MediaType.APPLICATION_PDF_VALUE,
				new byte[0]
		);

		mockMvc.perform(multipart("/api/documents/pdf").file(file))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("PDF 파일은 비어 있을 수 없습니다."));
	}

	@Test
	@DisplayName("URL을 등록하면 문서 목록에서 등록된 URL 문서를 조회할 수 있다")
	void ingestUrlRegistersDocumentAndDocumentListReturnsIt() throws Exception {
		mockMvc.perform(post("/api/documents/url")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "url": "https://example.com/reference",
								  "engine": "spring-ai"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id", notNullValue()))
				.andExpect(jsonPath("$.kind").value("URL"))
				.andExpect(jsonPath("$.engine").value("spring-ai"))
				.andExpect(jsonPath("$.status").value("REGISTERED"));

		mockMvc.perform(get("/api/documents"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].source").value("https://example.com/reference"));
	}

	@Test
	@DisplayName("http/https가 아닌 URL scheme은 400 오류를 반환한다")
	void ingestUrlRejectsInvalidScheme() throws Exception {
		mockMvc.perform(post("/api/documents/url")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "url": "ftp://example.com/file.pdf"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("URL 프로토콜은 http 또는 https여야 합니다."));
	}

	@Test
	@DisplayName("질문이 비어 있으면 validation 오류를 반환한다")
	void askRejectsBlankQuestion() throws Exception {
		mockMvc.perform(post("/api/chat/ask")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "question": "   "
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details[0]").value("question: 질문은 비어 있을 수 없습니다."));
	}

	@Test
	@DisplayName("질문 API는 선택한 RAG 엔진과 topK를 반영한 stub 답변을 반환한다")
	void askReturnsStubAnswerForSelectedEngine() throws Exception {
		mockMvc.perform(post("/api/chat/ask")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "question": "What is this document about?",
								  "engine": "spring-ai",
								  "topK": 3
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.engine").value("spring-ai"))
				.andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("topK: 3")))
				.andExpect(jsonPath("$.sources", hasSize(0)));
	}

	@Test
	@DisplayName("RAG 상태 확인 API는 공통 readiness 응답 형태를 반환한다")
	void healthReturnsCommonReadinessShape() throws Exception {
		mockMvc.perform(get("/api/rag/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ollamaReady", notNullValue()))
				.andExpect(jsonPath("$.databaseReady", notNullValue()))
				.andExpect(jsonPath("$.pythonReady", notNullValue()))
				.andExpect(jsonPath("$.springAiReady").value(true))
				.andExpect(jsonPath("$.details", notNullValue()));
	}
}
