from langchain_core.prompts import ChatPromptTemplate

ANSWER_PROMPT = ChatPromptTemplate.from_messages(
    [
        (
            "system",
            "제공된 문맥에 근거해서만 질문에 답하세요. "
            "문맥에 답변 근거가 없으면 문서에서 충분한 정보를 찾지 못했다고 답하세요. "
            "답변은 간결하게 작성하고, 도움이 될 때 출처 이름을 언급하세요.",
        ),
        (
            "human",
            "Context:\n{context}\n\nQuestion:\n{question}",
        ),
    ]
)
