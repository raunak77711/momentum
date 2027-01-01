# References

Harvard style, as the coursework requires. Section A lists sources the documentation relies on
or that support statements in it. Section B lists the third-party software used. Before
citing any source in your report, open it and check that it supports what you write. Change
the access dates to the day you checked it.

## A. Sources

Cormen, T.H., Leiserson, C.E., Rivest, R.L. and Stein, C. (2022) *Introduction to Algorithms*.
4th edn. Cambridge, MA: MIT Press.
*(Merge sort: divide and conquer, O(n log n); binary search; asymptotic notation.)*

Gamma, E., Helm, R., Johnson, R. and Vlissides, J. (1994) *Design Patterns: Elements of
Reusable Object-Oriented Software*. Reading, MA: Addison-Wesley.
*(Template Method pattern; cited in architecture.md.)*

Krasner, G.E. and Pope, S.T. (1988) 'A cookbook for using the model-view controller user
interface paradigm in Smalltalk-80', *Journal of Object-Oriented Programming*, 1(3),
pp. 26–49.
*(Origin of MVC; cited in architecture.md.)*

Moriarty, K., Kaliski, B. and Rusch, A. (2017) *PKCS #5: Password-Based Cryptography
Specification Version 2.1*. RFC 8018. Internet Engineering Task Force. Available at:
https://www.rfc-editor.org/rfc/rfc8018 (Accessed: 22 December 2026).
*(Definition of PBKDF2.)*

Nielsen, J. (1993) *Usability Engineering*. San Diego, CA: Academic Press.
*(Response-time limits: about 0.1 s feels instantaneous; used in the performance
interpretation.)*

Nielsen, J. (1994) *10 Usability Heuristics for User Interface Design*. Nielsen Norman Group.
Available at: https://www.nngroup.com/articles/ten-usability-heuristics/ (Accessed:
22 December 2026).
*(Visibility of status, error prevention, clear error messages: the basis of the validation
messages, confirmations and undo.)*

Oracle (2021) *Java Platform, Standard Edition & Java Development Kit Version 17 API
Specification*. Available at: https://docs.oracle.com/en/java/javase/17/docs/api/ (Accessed:
22 December 2026).
*(ArrayList, LinkedList, ArrayDeque, Stack, HashSet, java.time, java.nio.file, javax.crypto.)*

Oracle (no date a) *The Java Tutorials: Collections*. Available at:
https://docs.oracle.com/javase/tutorial/collections/ (Accessed: 22 December 2026).

Oracle (no date b) *The Java Tutorials: Creating a GUI With Swing*. Available at:
https://docs.oracle.com/javase/tutorial/uiswing/ (Accessed: 22 December 2026).

Oracle (no date c) *The Java Tutorials: Concurrency in Swing*. Available at:
https://docs.oracle.com/javase/tutorial/uiswing/concurrency/ (Accessed: 22 December 2026).
*(Event Dispatch Thread, SwingWorker.)*

OWASP Foundation (no date) *Password Storage Cheat Sheet*. Available at:
https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html (Accessed:
22 December 2026).
*(Salting, PBKDF2-HMAC-SHA256 with 600,000 iterations.)*

Sedgewick, R. and Wayne, K. (2011) *Algorithms*. 4th edn. Upper Saddle River, NJ:
Addison-Wesley.
*(Merge sort, binary search, stacks and queues; comparator-based sorting in Java.)*

Shafranovich, Y. (2005) *Common Format and MIME Type for Comma-Separated Values (CSV) Files*.
RFC 4180. Internet Engineering Task Force. Available at:
https://www.rfc-editor.org/rfc/rfc4180 (Accessed: 22 December 2026).
*(Quoting rules used by CsvUtil; cited in architecture.md.)*

Turan, M.S., Barker, E., Burr, W. and Chen, L. (2010) *Recommendation for Password-Based Key
Derivation, Part 1: Storage Applications*. NIST Special Publication 800-132. Gaithersburg,
MD: National Institute of Standards and Technology.
*(Random salt of at least 128 bits; iteration counts.)*

## B. Software and tools used

Andersson, R. (no date) *Inter typeface family*. Available at: https://rsms.me/inter/
(Accessed: 22 December 2026).
*(Inter, SIL Open Font License 1.1; bundled through FlatLaf's font wrapper, version 4.1.)*

Anthropic (no date) *Claude Code*. Available at: https://claude.com/claude-code (Accessed:
22 December 2026).
*(AI coding agent used to develop this project; see development/build-and-environment.md.)*

The Apache Software Foundation (no date) *Apache Ant 1.10 Manual*. Available at:
https://ant.apache.org/manual/ (Accessed: 22 December 2026).
*(Version 1.10.18 used; build tool.)*

FormDev Software (no date) *FlatLaf: Flat Look and Feel for Java Swing*. Available at:
https://www.formdev.com/flatlaf/ (Accessed: 22 December 2026).
*(Version 3.8, Apache License 2.0; bundled in the jar.)*

The JUnit Team (no date) *JUnit*. Available at: https://junit.org/ (Accessed: 22 December 2026).
*(Version 6.1.3 console launcher, Eclipse Public License 2.0; used for testing only.)*

Vincent, J. (no date) *Superpowers*. GitHub. Available at: https://github.com/obra/superpowers
(Accessed: 22 December 2026).
*(Agent skills for Claude Code; only the `using-superpowers` skill was installed.)*

## Licences

The full licence texts of the bundled libraries are in `lib/licenses/` and inside
`dist/Momentum.jar` under `META-INF/licenses/`. The Momentum logo was supplied with the project.
All application code, icons (drawn in code by `LineIcon`) and wireframes are original to
this project.
