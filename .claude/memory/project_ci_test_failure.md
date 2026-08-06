---
name: GitLab CI contextLoads test failure
description: NewsletterApplicationTests.contextLoads fails in GitLab CI because full Spring context cannot load without real infrastructure (MongoDB, API keys)
type: project
---

`NewsletterApplicationTests.contextLoads` consistently fails in GitLab CI with `IllegalStateException: Failed to load ApplicationContext`.

**Why:** The test uses `@SpringBootTest` which spins up the full application context. CI has no access to MongoDB Atlas, AWS SES credentials, Google GenAI API key, or OpenAI key — beans requiring these fail to initialize.

**How to apply:** When fixing tests or touching the CI pipeline, address this by adding `application-test.yml` with mock/stub values and annotating the test with `@ActiveProfiles("test")`, or use `@MockBean` for infrastructure-dependent beans, or add `@TestPropertySource` with dummy values so beans initialize.
