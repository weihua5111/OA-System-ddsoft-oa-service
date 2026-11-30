# SiRuan Open License 1.0

`SPDX-License-Identifier: LicenseRef-SiRuan-Open-1.0`

**Version 1.0 ｜ Effective: 2026-11-30 ｜ Copyright holder: Guangdong SiRuan Information Technology Co., Ltd.**
**Source repository**: https://gitcode.com/chen-weihua/oa-web

> This license permits free use, modification, distribution and commercial exploitation under one condition: keep the "Technical Support" notice that the software prints to standard output on startup. If you comply, you may use the software freely; if you do not, you have no license.

## Preamble

This is a source-code license that permits free use, modification, distribution and commercial exploitation.

It has exactly one condition: you must keep the "Technical Support" notice printed to standard output when the software starts. This software is a backend service with no user interface, so that startup notice is the license mark it presents to the world; its content is identical in substance to the "Technical Support" dialog in the frontend (oa-web).

If you comply, you may use this software in any way, including for commercial purposes, modification and closed-source redistribution. As for the acts of using, copying, modifying, merging, publishing, distributing, sublicensing and commercially exploiting the Software, no fee, no registration and no prior written permission is required.

To be clear: removing the runtime mark is not one of those acts and is not granted free of charge under this Agreement. If removal is genuinely needed, a separate written authorisation must be obtained and a licence fee paid under Article 2.6.

If you do not comply, you have no license to this software at all.

## License Basis (Explanatory)

The scope of the grant in this Agreement — use, copy, modify, merge, publish, distribute, sublicense and commercial exploitation, together with the "AS IS, without warranty" disclaimer — is modelled on the MIT License, with one additional condition: retention of the Runtime Mark (Article 2).

This Agreement may therefore be summarised as **"MIT grant scope + Runtime Mark retention condition"**. It shares the same SPDX identifier and clause structure with the frontend edition (oa-web), with "UI mark" replaced by "runtime mark" to suit a headless backend service.

Note, however, that this Agreement as a whole is **not** the MIT License. Its SPDX identifier is `LicenseRef-SiRuan-Open-1.0`; it must not be labelled as MIT, MIT License, or any OSI-approved license. The additional condition is an integral part of this Agreement: failure to comply means no license is granted, which differs from the unconditional grant of MIT.

Upstream MIT / Apache-2.0 components included in the Software (such as Flowable and MyBatis-Plus) remain licensed under their original terms. Their copyright and license notices are shipped with the repository (see Appendix A and NOTICE) and are unaffected by this Agreement.

## Article 1 — Definitions

1.1 **Software** means all source code, build artifacts, configuration files, database scripts, documentation and subsequent versions contained in this repository.

1.2 **Runtime Mark** means the "Technical Support" notice block printed to standard output (stdout / application log) when the Software starts successfully, containing: the heading "Technical Support", the name of the copyright holder, a notice of this license, the source repository address, the contact e-mail, and the statement of the retention condition.

1.3 **Standard output** includes content written by the process to stdout / stderr, and the same content forwarded to the console or log files by a logging framework.

1.4 **You** means the natural person, legal entity or other organisation exercising the rights granted by this Agreement.

## Article 2 — Retention of the Runtime Mark (the sole condition of this Agreement)

2.1 Every successful startup of the Software must print the "Technical Support" notice described in Article 1.2. Its content must not be deleted, hidden, filtered, suppressed or altered.

2.2 Position and form:

- **(a) Timing**: output before the application completes startup and begins serving requests, following the startup summary;
- **(b) Content**: at minimum — the heading "Technical Support"; the copyright holder "Guangdong SiRuan Information Technology Co., Ltd."; the license name "SiRuan Open License 1.0" and its SPDX identifier; the source repository `https://gitcode.com/chen-weihua/oa-web`; the contact e-mail `18826425029@qq.com`; and the statement that removal requires written authorisation;
- **(c) Consistency**: the content must match the official published version and be consistent with the "Technical Support" dialog of the frontend (oa-web) in repository address, contact details and license name.

2.3 The following acts constitute failure to retain the Runtime Mark:

- (a) deleting, commenting out, or skipping by compile-time or configuration switch the code that prints the notice;
- (b) suppressing or discarding that output through log levels, logback / log4j configuration, filters, interceptors, AOP, or a custom ConsoleAppender;
- (c) filtering, masking or deleting the output at runtime via startup scripts (sh / bat / systemd / Dockerfile / entrypoint), container stdout redirection, or log-collection rules (such as `grep -v` or discarding the first screen);
- (d) replacing, removing, adding or rewriting any text, link or contact detail in the notice block;
- (e) rewriting, redirecting, truncating or replacing the repository address, license name or SPDX identifier in it;
- (f) modifying the main class, wrapping the startup script or changing startup arguments to bypass the output;
- (g) removing the output after decompilation or repackaging.

2.4 If the distribution you obtained prints no such notice after startup, or its content has been altered or filtered, the distributor has not granted a license under this Agreement; you should obtain a compliant version from the official repository. Continued use of a non-compliant version is not authorised use under this Agreement.

2.5 The content of the notice is governed by the official published version. Adjusting only the output colours, separator characters, indentation or line breaks without changing the text or links is not a modification; deleting or altering text, replacing links, hiding fields, or adding statements inconsistent with the official version is a modification.

### 2.6 Removal Authorisation for the Runtime Mark (separate authorisation)【Important: paid authorisation】

- **(a)** The Runtime Mark described in Article 2.1 **may be removed**, but only with the prior written authorisation of the copyright holder;
- **(b)** With authorisation, the licensee may remove, suppress or rewrite that output within the authorised scope, and Article 2 no longer applies to it;
- **(c)** The authorisation letter shall state: the authorised entity, the software version, the scope of the mark (startup output / frontend dialog), the term, the purpose and the consideration;
- **(d)** Without written authorisation, Article 2 continues to apply; breach is handled under Article 4.

#### Fee schedule

Removal authorisation is charged per authorised entity, at the standard price for each authorised entity per year:

| Taxpayer category | Standard price |
| --- | --- |
| General taxpayer | RMB 2,400 (two thousand four hundred yuan) |
| Small-scale taxpayer | RMB 1,900 (one thousand nine hundred yuan) |

"One authorised entity" means one independent legal person or other organisation; branches established by the same entity are treated as the same entity, while its parent, subsidiaries, sister companies and other affiliated legal persons are charged separately. The taxpayer category is determined by the entity's valid tax registration status at the time of signing; natural persons and other inapplicable cases are agreed in the authorisation letter.

A term of two years or more may enjoy a discount. The specific quotation, discount and settlement method are governed by the authorisation letter signed by both parties. Enquiries: 18826425029@qq.com.

## Article 3 — Grant

Subject to continued compliance with Article 2, the copyright holder grants you a worldwide, royalty-free, non-exclusive, sublicensable copyright license to:

3.1 use, copy, modify, merge, publish and distribute the Software;

3.2 use the Software for any purpose, including commercial use, internal operation and delivery to third parties;

3.3 redistribute modified versions under any license, including a proprietary license, without any obligation to disclose your modifications;

3.4 exercise the above rights without payment, registration or prior written permission. This paragraph applies only to the acts listed in 3.1 to 3.3 and does not cover the removal under Article 2.6;

3.5 where removal authorisation has been obtained under Article 2.6, the remaining rights under Article 3 are unaffected.

## Article 4 — Exclusion of License

**4.1 【Consequence of breach】** Failure to comply with Article 2, or removal, filtering or suppression of the Runtime Mark without written authorisation under Article 2.6, automatically terminates all rights granted by this Agreement from the date of non-compliance; any use of the Software by you is then unauthorised use.

4.2 All rights not expressly granted are reserved by the copyright holder.

## Article 5 — Third-party components

Third-party components, drivers, fonts and data resources included in the Software are licensed under their own terms and are not governed by this Agreement. In case of conflict, the third-party license prevails.

## Article 6 — Disclaimer

The Software is provided "AS IS", without warranty of any kind, express or implied, including but not limited to the warranties of merchantability, fitness for a particular purpose and non-infringement. In no event shall the copyright holder be liable for any claim, damage or other liability arising from the Software or its use.

## Article 7 — Termination and reinstatement

7.1 If you breach Article 2, this Agreement terminates automatically.

7.2 If, within 30 days of notice from the copyright holder, you restore the Runtime Mark required by Article 2 and cease all non-compliant use, this Agreement is reinstated from the date of restoration.

7.3 Termination does not affect the copyright holder's right to claim for infringements occurring before termination.

## Article 8 — Miscellaneous

8.1 This Agreement is governed by the laws of the People's Republic of China.

8.2 Disputes arising from this Agreement are subject to the jurisdiction of the competent people's court at the copyright holder's domicile.

8.3 If any provision is held invalid, the remaining provisions remain in force.

8.4 The Chinese version prevails; this English version is for reference only.

---

## Notes (please read)

1. This Agreement has one condition only: keep the "Technical Support" notice printed on successful startup (Article 2).
2. Do not delete, comment out or skip that output, and do not filter it away with log levels, logging configuration, startup scripts or container log-collection rules. Dropping the output via redirection is as much a breach as deleting the code (Article 2.3(b)(c)).
3. The text, links and contact details in the notice must not be modified; adjusting only colours, separators or indentation is not a modification (Article 2.5).
4. If removal is genuinely needed, obtain prior written authorisation and pay the licence fee (Article 2.6). Standard price: RMB 2,400/year for general taxpayers, RMB 1,900/year for small-scale taxpayers, per authorised entity.
5. Removing the mark without written authorisation terminates all rights granted by this Agreement; such use is unauthorised and may be pursued for infringement (Article 4.1).
6. Upstream open-source components remain under their original licenses and are not governed by this Agreement (Article 5, Appendix A).

---

Copyright holder: Guangdong SiRuan Information Technology Co., Ltd.
Source repository: https://gitcode.com/chen-weihua/oa-web
Contact: 18826425029@qq.com
