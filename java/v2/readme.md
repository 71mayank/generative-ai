Some endpoints are implemented
rag and codegen
/ endpoint returns back the documentation

http://localhost:8080/

-- will not work no such string in the doc value http://localhost:8080/rag?q=GenAI
http://localhost:8080/rag?q=rag
-- works fine
Expected output [MOCK LLM] Based on docs: Retrieval Augmented Generation (RAG) mixes LLM output with real data.

http://localhost:8080/rag?q=ai

[MOCK LLM] Based on docs: Generative AI creates new content like text, code, and images.

http://localhost:8080/codegen?spec=login+form
