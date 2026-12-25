# Jiudge - 產品內部規格 (Product Internal Specification, PIS)

<link rel="stylesheet" href="data:text/css;charset=utf-8,
/* 本連結的規則由 doc-table 技能的 fit_tables.py 產生, 請勿手動修改. 計算環境: 主題 github-dark, 寬度設定 large, 內容寬度 1160 px. */
table :not(pre) > code{white-space:nowrap!important}
table ul{padding-left:1.1em!important}
/* 第 1 張表 */
%23_html > table:nth-of-type(1) > * > tr > :nth-child(1){white-space:nowrap}
%23_html > table:nth-of-type(1) > thead > tr > :nth-child(2){white-space:nowrap}
/* tab-1-1 */
blockquote:has(%23tab-1-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-1) + table > * > tr > :nth-child(2){width:48%25}
blockquote:has(%23tab-1-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-1-1) + table > * > tr > :nth-child(3){width:52%25}
blockquote:has(%23tab-1-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-1-2 */
blockquote:has(%23tab-1-2) + table > * > tr > :nth-child(1){width:11%25}
blockquote:has(%23tab-1-2) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-2) + table > * > tr > :nth-child(2){width:54%25}
blockquote:has(%23tab-1-2) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-1-2) + table > * > tr > :nth-child(3){width:35%25}
blockquote:has(%23tab-1-2) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-1-3 */
blockquote:has(%23tab-1-3) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-3) + table > * > tr > :nth-child(2){width:61%25}
blockquote:has(%23tab-1-3) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-1-3) + table > * > tr > :nth-child(3){width:39%25}
blockquote:has(%23tab-1-3) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-1-4 */
blockquote:has(%23tab-1-4) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-4) + table > * > tr > :nth-child(2){width:55%25}
blockquote:has(%23tab-1-4) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-1-4) + table > * > tr > :nth-child(3){width:45%25}
blockquote:has(%23tab-1-4) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-1-5 */
blockquote:has(%23tab-1-5) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-5) + table > * > tr > :nth-child(2){width:18%25}
blockquote:has(%23tab-1-5) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-1-5) + table > * > tr > :nth-child(3){width:54%25}
blockquote:has(%23tab-1-5) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-1-5) + table > * > tr > :nth-child(4){width:28%25}
blockquote:has(%23tab-1-5) + table > thead > tr > :nth-child(4){white-space:nowrap}
/* tab-1-6 */
blockquote:has(%23tab-1-6) + table > * > tr > :nth-child(1){width:28%25}
blockquote:has(%23tab-1-6) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-1-6) + table > * > tr > :nth-child(2){width:72%25}
blockquote:has(%23tab-1-6) + table > thead > tr > :nth-child(2){white-space:nowrap}
/* tab-2-1 */
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(3){width:19%25}
blockquote:has(%23tab-2-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(5){width:37%25}
blockquote:has(%23tab-2-1) + table > thead > tr > :nth-child(5){white-space:nowrap}
blockquote:has(%23tab-2-1) + table > * > tr > :nth-child(6){width:44%25}
blockquote:has(%23tab-2-1) + table > thead > tr > :nth-child(6){white-space:nowrap}
/* tab-2-3 */
blockquote:has(%23tab-2-3) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-2-3) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-2-3) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-2-3) + table > * > tr > :nth-child(4){width:55%25}
blockquote:has(%23tab-2-3) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-2-3) + table > * > tr > :nth-child(5){width:45%25}
blockquote:has(%23tab-2-3) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-2-4 */
blockquote:has(%23tab-2-4) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-2-4) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-2-4) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-2-4) + table > * > tr > :nth-child(4){width:36%25}
blockquote:has(%23tab-2-4) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-2-4) + table > * > tr > :nth-child(5){width:64%25}
blockquote:has(%23tab-2-4) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-2-5 */
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(2){width:20%25}
blockquote:has(%23tab-2-5) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(4){width:28%25}
blockquote:has(%23tab-2-5) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(5){width:21%25}
blockquote:has(%23tab-2-5) + table > thead > tr > :nth-child(5){white-space:nowrap}
blockquote:has(%23tab-2-5) + table > * > tr > :nth-child(6){width:31%25}
blockquote:has(%23tab-2-5) + table > thead > tr > :nth-child(6){white-space:nowrap}
/* tab-2-6 */
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(4){width:24%25}
blockquote:has(%23tab-2-6) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(5){width:34%25}
blockquote:has(%23tab-2-6) + table > thead > tr > :nth-child(5){white-space:nowrap}
blockquote:has(%23tab-2-6) + table > * > tr > :nth-child(6){width:42%25}
blockquote:has(%23tab-2-6) + table > thead > tr > :nth-child(6){white-space:nowrap}
/* tab-3-2 */
blockquote:has(%23tab-3-2) + table > * > tr > :nth-child(1){width:26%25}
blockquote:has(%23tab-3-2) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-3-2) + table > * > tr > :nth-child(2){width:57%25}
blockquote:has(%23tab-3-2) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-3-2) + table > * > tr > :nth-child(3){width:17%25}
blockquote:has(%23tab-3-2) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-4-1 */
blockquote:has(%23tab-4-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-1) + table > * > tr > :nth-child(2){width:16%25}
blockquote:has(%23tab-4-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-1) + table > * > tr > :nth-child(3){width:41%25}
blockquote:has(%23tab-4-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-1) + table > * > tr > :nth-child(4){width:20%25}
blockquote:has(%23tab-4-1) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-4-1) + table > * > tr > :nth-child(5){width:23%25}
blockquote:has(%23tab-4-1) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-4-2 */
blockquote:has(%23tab-4-2) + table > * > tr > :nth-child(1){width:18%25}
blockquote:has(%23tab-4-2) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-2) + table > * > tr > :nth-child(2){width:19%25}
blockquote:has(%23tab-4-2) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-2) + table > * > tr > :nth-child(3){width:25%25}
blockquote:has(%23tab-4-2) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-2) + table > * > tr > :nth-child(4){width:19%25}
blockquote:has(%23tab-4-2) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-4-2) + table > * > tr > :nth-child(5){width:19%25}
blockquote:has(%23tab-4-2) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-4-3 */
blockquote:has(%23tab-4-3) + table > * > tr > :nth-child(1){width:32%25}
blockquote:has(%23tab-4-3) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-3) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-3) + table > * > tr > :nth-child(3){width:31%25}
blockquote:has(%23tab-4-3) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-3) + table > * > tr > :nth-child(4){width:15%25}
blockquote:has(%23tab-4-3) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-4-3) + table > * > tr > :nth-child(5){width:22%25}
blockquote:has(%23tab-4-3) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-4-4 */
blockquote:has(%23tab-4-4) + table > * > tr > :nth-child(1){width:17%25}
blockquote:has(%23tab-4-4) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-4) + table > * > tr > :nth-child(2){width:36%25}
blockquote:has(%23tab-4-4) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-4) + table > * > tr > :nth-child(3){width:18%25}
blockquote:has(%23tab-4-4) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-4) + table > * > tr > :nth-child(4){width:29%25}
blockquote:has(%23tab-4-4) + table > thead > tr > :nth-child(4){white-space:nowrap}
/* tab-4-5 */
blockquote:has(%23tab-4-5) + table > * > tr > :nth-child(1){width:17%25}
blockquote:has(%23tab-4-5) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-5) + table > * > tr > :nth-child(2){width:55%25}
blockquote:has(%23tab-4-5) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-5) + table > * > tr > :nth-child(3){width:28%25}
blockquote:has(%23tab-4-5) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-4-8 */
blockquote:has(%23tab-4-8) + table > * > tr > :nth-child(1){width:36%25}
blockquote:has(%23tab-4-8) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-8) + table > * > tr > :nth-child(2){width:64%25}
blockquote:has(%23tab-4-8) + table > thead > tr > :nth-child(2){white-space:nowrap}
/* tab-4-9 */
blockquote:has(%23tab-4-9) + table > * > tr > :nth-child(1){width:16%25}
blockquote:has(%23tab-4-9) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-9) + table > * > tr > :nth-child(2){width:33%25}
blockquote:has(%23tab-4-9) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-9) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-9) + table > * > tr > :nth-child(4){width:51%25}
blockquote:has(%23tab-4-9) + table > thead > tr > :nth-child(4){white-space:nowrap}
/* tab-4-10 */
blockquote:has(%23tab-4-10) + table > * > tr > :nth-child(1){width:47%25}
blockquote:has(%23tab-4-10) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-4-10) + table > * > tr > :nth-child(2){width:53%25}
blockquote:has(%23tab-4-10) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-4-10) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-4-10) + table > * > tr > :nth-child(4){white-space:nowrap}
/* tab-5-1 */
blockquote:has(%23tab-5-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-5-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
/* tab-5-4 */
blockquote:has(%23tab-5-4) + table > * > tr > :nth-child(1){width:29%25}
blockquote:has(%23tab-5-4) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-5-4) + table > * > tr > :nth-child(2){width:71%25}
blockquote:has(%23tab-5-4) + table > thead > tr > :nth-child(2){white-space:nowrap}
/* tab-5-5 */
blockquote:has(%23tab-5-5) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-5-5) + table > * > tr > :nth-child(2){width:63%25}
blockquote:has(%23tab-5-5) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-5-5) + table > * > tr > :nth-child(3){width:37%25}
blockquote:has(%23tab-5-5) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-6-1 */
blockquote:has(%23tab-6-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-1) + table > * > tr > :nth-child(2){width:17%25}
blockquote:has(%23tab-6-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-1) + table > * > tr > :nth-child(3){width:47%25}
blockquote:has(%23tab-6-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-6-1) + table > * > tr > :nth-child(4){width:36%25}
blockquote:has(%23tab-6-1) + table > thead > tr > :nth-child(4){white-space:nowrap}
/* tab-6-4 */
blockquote:has(%23tab-6-4) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-4) + table > * > tr > :nth-child(2){width:46%25}
blockquote:has(%23tab-6-4) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-4) + table > * > tr > :nth-child(3){width:54%25}
blockquote:has(%23tab-6-4) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-6-2 */
blockquote:has(%23tab-6-2) + table > * > tr > :nth-child(1){width:22%25}
blockquote:has(%23tab-6-2) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-2) + table > * > tr > :nth-child(2){width:26%25}
blockquote:has(%23tab-6-2) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-2) + table > * > tr > :nth-child(3){width:52%25}
blockquote:has(%23tab-6-2) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-6-3 */
blockquote:has(%23tab-6-3) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-3) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-3) + table > * > tr > :nth-child(3){width:31%25}
blockquote:has(%23tab-6-3) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-6-3) + table > * > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-6-3) + table > * > tr > :nth-child(5){width:69%25}
blockquote:has(%23tab-6-3) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-6-5 */
blockquote:has(%23tab-6-5) + table > * > tr > :nth-child(1){width:24%25}
blockquote:has(%23tab-6-5) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-5) + table > * > tr > :nth-child(2){width:31%25}
blockquote:has(%23tab-6-5) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-5) + table > * > tr > :nth-child(3){width:14%25}
blockquote:has(%23tab-6-5) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-6-5) + table > * > tr > :nth-child(4){width:16%25}
blockquote:has(%23tab-6-5) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-6-5) + table > * > tr > :nth-child(5){width:15%25}
blockquote:has(%23tab-6-5) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-6-9 */
blockquote:has(%23tab-6-9) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-6-9) + table > * > tr > :nth-child(2){width:27%25}
blockquote:has(%23tab-6-9) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-6-9) + table > * > tr > :nth-child(3){width:73%25}
blockquote:has(%23tab-6-9) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-7-1 */
blockquote:has(%23tab-7-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-7-1) + table > * > tr > :nth-child(2){width:46%25}
blockquote:has(%23tab-7-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-7-1) + table > * > tr > :nth-child(3){width:54%25}
blockquote:has(%23tab-7-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-7-1) + table > * > tr > :nth-child(4){white-space:nowrap}
/* tab-7-2 */
blockquote:has(%23tab-7-2) + table > * > tr > :nth-child(1){width:29%25}
blockquote:has(%23tab-7-2) + table > thead > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-7-2) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-7-2) + table > * > tr > :nth-child(3){width:20%25}
blockquote:has(%23tab-7-2) + table > thead > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-7-2) + table > * > tr > :nth-child(4){width:24%25}
blockquote:has(%23tab-7-2) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-7-2) + table > * > tr > :nth-child(5){width:27%25}
blockquote:has(%23tab-7-2) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-8-1 */
blockquote:has(%23tab-8-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-8-1) + table > * > tr > :nth-child(2){width:67%25}
blockquote:has(%23tab-8-1) + table > thead > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-8-1) + table > * > tr > :nth-child(3){width:33%25}
blockquote:has(%23tab-8-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
/* tab-9-1 */
blockquote:has(%23tab-9-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-9-1) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-9-1) + table > * > tr > :nth-child(3){white-space:nowrap}
blockquote:has(%23tab-9-1) + table > * > tr > :nth-child(4){width:60%25}
blockquote:has(%23tab-9-1) + table > thead > tr > :nth-child(4){white-space:nowrap}
blockquote:has(%23tab-9-1) + table > * > tr > :nth-child(5){width:40%25}
blockquote:has(%23tab-9-1) + table > thead > tr > :nth-child(5){white-space:nowrap}
/* tab-12-1 */
blockquote:has(%23tab-12-1) + table > * > tr > :nth-child(1){white-space:nowrap}
blockquote:has(%23tab-12-1) + table > * > tr > :nth-child(2){white-space:nowrap}
blockquote:has(%23tab-12-1) + table > thead > tr > :nth-child(3){white-space:nowrap}
">

| 項&#8288;目&numsp;&numsp;&numsp;&numsp; | 內容 |
|:---|:---|
| 文件版本 | v0.28 |
| 撰寫日期 | 2026-12-25 |
| 狀態 | 草案 (Draft) |
| 依據 | Jiudge 市場需求規格 (MRS) v0.8, 產品外部規格 (PES) v0.28, UX 規格書 v0.27, 系統架構分析 v0.24 |
| 文件範疇 | 定義各元件的內部設計, 即模組的劃分, 保存的資料與格式, 資料夾與檔名, 介面, 核心邏輯與參數, 背景執行與建置, 以及達成 PES 與 UX 規格書所定結果的門檻, 時間與尺寸, 畫面的排列, 狀態轉換表與例外的彙整, 和訊息的逐字文字. 不規定使用者得到的結果與操作的行為 (由 PES 規定), 畫面的外觀 (由 UX 規格書規定), 以及元件的劃分與選型的理由 (由系統架構分析規定) |

本文件沿用 MRS, PES, UX 規格書與系統架構分析的用語, 包括規劃路線, 錄製軌跡, 地圖資料, Jiudge 資料夾, 規劃草稿, 錄製區段, 錄製暫存檔, 更新暫存區與地圖資料清單, 以及系統架構分析的單位名稱 (主 Activity, 下載服務, 錄製服務, 影片製作服務) 與共用元件名稱. 另使用下列名稱:

- Android 為 Jiudge 配置, 並於解除安裝 Jiudge 時一併刪除的儲存空間, 以下稱為**專屬空間**.
- 規劃路線與錄製軌跡各以一個檔案存放於 Jiudge 資料夾, 這些檔案以下稱為**路線檔案**.
- Jiudge 掃描底圖取出可搜尋的地點, 寫成一個檔案供地點搜尋, 剖面圖與影片使用, 這個檔案以下稱為**地點索引** ([§2.6](#sec-2-6)).
- UX 規格書所依據的設計系統 Material Design 3, 以下稱為 **M3**.

架構決策以系統架構分析的編號指稱, 例如 AD-8. PES 的章節以 "PES §9.4" 的形式指稱.

# <a id="sec-1"></a>1. 模組劃分

Jiudge 的程式在一個行程內執行, 由系統架構分析的四個單位 (主 Activity, 下載服務, 錄製服務, 影片製作服務) 與系統架構分析表 2-1 的九個共用元件組成. 本章把它們展開為模組. 四個單位的模組見 [§1.1](#sec-1-1) 至 [§1.4](#sec-1-4), 共用元件與座標換算工具的模組見 [§1.5](#sec-1-5), 各單位皆會呼叫而不屬於任何元件的基礎模組見 [§1.6](#sec-1-6), 依賴的方向與打破循環的方式見 [§1.7](#sec-1-7).

模組名稱即程式中的類別或物件名稱. 各表的依賴欄只列直接呼叫的模組; 只依賴基礎模組 [§1.6](#sec-1-6) 者, 依賴欄寫 "基礎模組".

## <a id="sec-1-1"></a>1.1 主 Activity

主 Activity 承載 PES 第 11 章的全部畫面. 每張畫面的狀態由一個**狀態持有者**負責, 即一個一般的 Kotlin 類別, 以 Compose 的可觀察狀態或 `StateFlow` 對畫面提供資料, 並接收畫面上的操作. 狀態持有者由 `MainActivity` 在 `onCreate` 建立, 在 `onDestroy` 釋放. 主 Activity 自行處理設定變更而不重建 (AD-16), 狀態持有者是一般類別, 不使用 Jetpack 的 ViewModel, 因為主 Activity 不重建, 狀態不需跨越重建保存. 未採用 ViewModel, 它須另加相依套件而沒有對應的需求. 必須在行程終止後保留的狀態, 由各狀態持有者寫入專屬空間 ([第 2 章](#sec-2)).

主 Activity 的模組如[表 1-1](#tab-1-1).

> <a id="tab-1-1"></a><small>表 1-1. 主 Activity 的模組</small>

| 模組 | 職責 | 依賴的模組 |
|---|---|---|
| `MainActivity` | 唯一的 Activity. 建立並持有本表其餘模組, 並把路線指稱的改變轉告它們 ([§4.2.7](#sec-4-2-7)); 接收啟動器, 通知與其他 App 傳來的 intent ([§4.3](#sec-4-3)); 持有向系統要求權限與開啟系統設定頁的 launcher; 依 `ScreenNavigator` 顯示目前的畫面 | 本表其餘模組 |
| `ScreenNavigator` | 畫面堆疊. 記錄目前的畫面與統計畫面, 照片檢視畫面的開啟來源, 處理返回鍵 | 無 |
| `LaunchCoordinator` | 主 Activity 建立時決定第一個畫面 (下載畫面或地圖畫面), 要求錄製服務進行恢復的檢查, 套用待套用的地圖資料清單, 並依 [§6.5](#sec-6-5) 的順序排定進入地圖畫面時的事項 (未儲存的錄製, 未儲存的規劃或規劃草稿無法讀取, 待匯入的 GPX 檔, 影片製作的結果). 錄製服務因沒有位置權限而未成為前景服務時, 維持與它的連接 ([§7.3](#sec-7-3)). 行程啟動時沒有檔案存取權者, 取得後補做先前版本的轉換與刪除 ([§3.1](#sec-3-1), [§3.4](#sec-3-4)). 錄製期間主 Activity 進入 `onStart` 時, 要求錄製服務查詢新照片 | `RecordingService` 的命令, `RecordingStatus`, `PlanEditor`, `ImportCoordinator`, `MapDataManifest`, `MapDataHealth`, `ProcessStartup`, `AppSettings` |
| `DownloadScreenState` | 下載畫面. 計算所需空間, 發出下載的命令, 顯示 `DownloadStatus` 的進度與失敗原因 | `DownloadService` 的命令, `DownloadStatus`, `MapDataManifest`, `AppSettings`, `DownloadSpace` |
| `MapScreenState` | 地圖畫面. 地圖的位置, 縮放與方向模式, 定位鍵與錄製中的移動 ([§5.14](#sec-5-14)), 地圖畫面的狀態 (地圖狀態, 編輯, 量測, 符號說明), 卡片, 面板與 banner 的條件. 地圖畫面可見時向定位元件提出開啟定位的要求 | `OpenedPaths`, `PlanEditor`, `RecordingControl`, `PhotoLookup`, `PhotoMarkers`, `GpsSource`, `HeadingProvider`, `RudyMapView`, `PathOverlayLayer`, `SymbolIdentifier`, `PlaceIndex`, `RecordingStatus`, `DownloadStatus`, `VideoStatus`, `AppSettings`, `DownloadService` 的命令, `ScreenNavigator`, `DemElevation`, `TraceStatsCalculator`, `ExportCoordinator`, `FileManagerState` ("製作影片" 對話框) |
| `RecordingControl` | 錄製的對話框, 開始與繼續錄製前的權限要求, 發出錄製的命令, 呈現命令的結果. 接續錄製期間由 `OpenedPaths` 移出原檔, 沒有儲存時放回 | `RecordingService` 的命令, `RecordingStatus`, `OpenedPaths`, `PermissionCoordinator`, `ScreenNavigator` |
| `PhotoLookup` | 在相簿中尋找已開啟的路線與本次錄製的照片, 保存找到的照片與其在路線上的位置, 供地圖, 張數與照片檢視畫面使用, 並在相簿改變時重新尋找 ([§5.4.3](#sec-5-4-3)) | `PhotoAlbum`, `OpenedPaths`, `RecordingStatus` |
| `PhotoMarkers` | 照片標記的合一, 縮圖與點選的判定 ([§5.4.4](#sec-5-4-4)) | `PhotoReader`, `MapProjection` |
| `MapUpdateState` | 地圖更新的對話框與進度. 發出檢查, 更新與取消的命令, 套用新版, 保存最近一次檢查的結果與失敗原因. 由主選單與狀態檢查畫面共用 | `DownloadService` 的命令, `DownloadStatus`, `MapDataManifest`, `PermissionCoordinator`, `DownloadSpace` |
| `OpenedPaths` | 已開啟路線的清單與疊放順序, 讀取路線檔案供地圖顯示, 寫入與還原已開啟路線的清單 ([§2.8](#sec-2-8)) | `PathStore`, `AppPaths`, `GeoMath` |
| `PlanEditor` | 規劃路線的編輯與量測. 持有點與路段, 發動與取消路線計算, 每次變更後寫入規劃草稿 ([§2.3](#sec-2-3)), 儲存時經 `PathStore` 寫入路線檔案 | `RouteCalculator`, `TraceStatsCalculator`, `PathStore`, `AppPaths`, `OpenedPaths`, `GeoMath` |
| `FileManagerState` | 檔案管理畫面. 掃描路線子資料夾產生清單, 搜尋與排序, 改名與刪除, 接續錄製中的註明. 另持有 "搜尋照片" 與 "製作影片" 對話框的狀態, 供本畫面與路線卡共用 | `PathStore`, `PathSummaryCache`, `RecordingStatus`, `RecordingControl`, `AppSettings`, `ImportCoordinator`, `ExportCoordinator`, `OpenedPaths`, `StatsScreenState`, `PhotoDescriptionEditor`, `PhotoReader`, `ScreenNavigator`, `VideoTimeline` |
| `StatsScreenState` | 統計畫面. 取得統計數據與剖面圖的取樣, 剖面圖上的地點, 地點的移除與寫入 | `TraceStatsCalculator`, `PlaceIndex`, `ProfilePlaces`, `PathStore`, `ProfileChartPainter`, `AppSettings`, `OpenedPaths`, `RecordingStatus`, `GeoMath` |
| `PhotoViewerState` | 照片檢視畫面. 依拍攝時間列出所點選的照片標記代表的照片與描述, 從軌跡移除照片. 照片檔由畫面經 `PhotoReader` 讀取 | `PhotoLookup`, `PhotoReader`, `PhotoDescriptionEditor`, `PathStore`, `RecordingStatus`, `OpenedPaths`, `ScreenNavigator`, `RecordingService` 的命令 |
| `PhotoDescriptionEditor` | "照片描述" 對話框的狀態, 把描述寫入路線檔案或本次錄製 ([§5.4.5](#sec-5-4-5)). 由照片檢視畫面與 "製作影片" 對話框共用 | `PathStore`, `OpenedPaths`, `RecordingStatus`, `RecordingService` 的命令 |
| `PreflightState` | 狀態檢查畫面. 讀取各權限, 手機定位功能與地圖版本的狀態. 地圖更新的進度與套用由 `MapUpdateState` 提供 | `PermissionCoordinator`, `GpsSource`, `MapDataManifest`, `MapUpdateState` |
| `ImportCoordinator` | 匯入 GPX 檔的單一入口. 接收檔案挑選器, 開啟與分享三種來源, 依畫面的狀態延後處理, 讀取與轉換, 顯示名稱對話框, 經 `PathStore` 寫入 | `GpxImporter`, `PathStore`, `AppPaths`, `OpenedPaths`, `ScreenNavigator`, `ProcessStartup` |
| `ExportCoordinator` | 匯出 GPX 檔, 分享 GPX 檔, 存成圖片, 提供可放入影片的照片, 在製作影片前搜尋照片並加入錄製軌跡 ([§5.4.6](#sec-5-4-6)), 以及發出影片製作的命令. 圖片由 `PathImage` 產生 | `PathImage`, `GpxExporter`, `PathStore`, `ShareProvider`, `TraceStatsCalculator`, `PhotoAlbum`, `PhotoReader`, `OpenedPaths`, `VideoService` 的命令, `AppSettings`, `RecordingStatus`, `VideoStatus`, `DemElevation` |
| `PathImage` | 組合地圖, 路線, 剖面圖, 統計數據與來源的標示, 產生一條路線的 PNG 圖片 ([§5.11](#sec-5-11)). 由 `RouteFit` 決定地圖框住路線的範圍, 縮放與圖磚的邊長 | `MapImageRenderer`, `PathPainter`, `ProfileChartPainter`, `ProfilePlaces`, `PlaceIndex`, `TraceStatsCalculator`, `DemElevation`, `PathScene`, `SlopeSampler`, `ElevationSource`, `MapProjection`, 統計畫面的 `statGroups`, `ProfileChartColors` 與 `SlopeClass.arrowColor` |
| `PermissionCoordinator` | 依 PES §2.3, §9.2 與 §9.3 的順序檢查與要求權限, 判定被拒且系統不再詢問的情形, 回到 Jiudge 時重新檢查 | 無 |

## <a id="sec-1-2"></a>1.2 下載服務

下載服務負責首次下載, 補下載與地圖更新, 一次只執行一項工作 (AD-11).

下載服務的模組如[表 1-2](#tab-1-2).

> <a id="tab-1-2"></a><small>表 1-2. 下載服務的模組</small>

| 模組 | 職責 | 依賴的模組 |
|---|---|---|
| `DownloadService` | 前景服務. 接收命令 ([§4.1.1](#sec-4-1-1)), 持有喚醒鎖與 Wi-Fi 鎖, 發出下載與更新的通知 | `DownloadWork`, `DownloadStatus`, `Messages` |
| `DownloadWork` | 安裝, 更新, 查詢下載量與檢查新版四項工作的流程, 把進度與結果寫入 `DownloadStatus` 與地圖資料清單 | `MapDataCatalog`, `MapDataInstaller`, `MapUpdateChecker`, `MapDataManifest`, `DownloadStatus` |
| `MapDataCatalog` | 四項地圖資料各自的檔案, 鏡像站的網址與順序, 安裝方式與驗證條件 | 基礎模組 |
| `Downloader` | 以 HTTPS 下載單一檔案, 依續傳紀錄 ([§2.10](#sec-2-10)) 從中斷處續傳, 依序改用鏡像站 | `HttpRequest`, 基礎模組 |
| `HttpRequest` | 送出一個 HTTP 要求, 判定錯誤代碼與檔案的版本時刻 ([§8.4](#sec-8-4)), 依序嘗試鏡像站 | 基礎模組 |
| `RemoteFiles` | 不下載檔案, 向網站查詢檔案的版本與大小, 以及壓縮檔解壓縮後的大小 ([§8.3](#sec-8-3)) | `HttpRequest` |
| `VersionDirs` | 選取可續傳或重用的版本資料夾, 讀寫完成標記與已下載檔案的紀錄 ([§3.4](#sec-3-4)) | `AppPaths`, `MapDataManifest`, `SafeWrite` |
| `MapDataInstaller` | 檢查下載完成的檔案大小, 解壓縮, 把檔案放到該項的版本資料夾 ([§3.4](#sec-3-4)) | `Downloader`, `ZipExtractor`, `RemoteFiles`, `VersionDirs`, `MapDataCatalog` |
| `ZipExtractor` | 解壓縮壓縮檔中指定的項目 | 無 |
| `MapUpdateChecker` | 向鏡像站查詢各項的版本與大小, 與 `MapDataManifest` 比對, 產生地圖更新的項目狀態 | `MapDataCatalog`, `RemoteFiles`, `MapDataManifest`, `Downloader`, `VersionDirs` |
| `DownloadSpace`, `DownloadText` | 所需空間與剩餘空間的計算, 大小, 項目名稱, 下載的進度與失敗原因的文字, 供通知, 下載畫面, 狀態檢查畫面與地圖更新對話框共用 | `Messages`, `AppPaths` |
| `DownloadStatus` | 行程內共享的狀態, 提供首次下載與地圖更新的進度, 結果與失敗原因 ([§4.1.1](#sec-4-1-1)). 唯一的寫入者為 `DownloadService` | 無 |

## <a id="sec-1-3"></a>1.3 錄製服務

錄製服務負責錄製期間 (錄製中與已暫停) 的全部計算與寫入 (AD-7, AD-8).

錄製服務的模組如[表 1-3](#tab-1-3).

> <a id="tab-1-3"></a><small>表 1-3. 錄製服務的模組</small>

| 模組 | 職責 | 依賴的模組 |
|---|---|---|
| `RecordingService` | 前景服務. 接收命令 ([§4.1.2](#sec-4-1-2)), 持有喚醒鎖, 錄製中向定位元件提出開啟定位的要求, 更新錄製的通知. 使用者從最近使用的 App 清單移除 Jiudge 時不結束錄製 | `RecordingServiceWork`, `RecordingNotifier`, `GpsSource`, `RecordingStatus`, `RecordingSession`, `PhotoWatcher`, `PathStore`, `PhotoAlbum`, `DemElevation` |
| `RecordingServiceWork` | 在專用執行緒上依序處理命令, 定位與照片, 使異常與相簿的監看符合錄製的狀態 ([§7.4](#sec-7-4)) | `RecordingSession`, `PhotoWatcher`, `RecordingAlerts`, `RecordingStatus` |
| `RecordingNotifier` | 錄製與異常的通知的內容與建立 ([§4.3.5](#sec-4-3-5)) | `Messages` |
| `RecordingSession` | 錄製的狀態機 (未錄製, 錄製中, 已暫停) 與本次錄製的完整點序列, 錄製區段, 照片的紀錄與位置. 計算錄製的資訊. 經 `FixGate` 判定的點交給 `RecordingJournal` 寫入, 儲存時經 `PathStore` 產生路線檔案 | `FixGate`, `RecordingJournal`, `PathStore`, `RunningTotals`, `RecordingStatus`, `TraceCodec` |
| `FixGate` | 依[表 5-1](#tab-5-1) 判定每個定位是否寫入 | `GeoMath` |
| `RecordingJournal` | 錄製暫存檔 ([§2.2](#sec-2-2)) 唯一的讀寫者. 建立, 逐點附加並同步寫入儲存裝置, 恢復時讀取, 儲存成功或確認不儲存後刪除 | `AppPaths`, `TraceCodec` |
| `PhotoWatcher` | 錄製期間監看相簿, 把錄製中以相機拍攝的照片交給 `RecordingSession` 加入 ([§5.4.2](#sec-5-4-2)) | `PhotoAlbum` |
| `RecordingAlerts` | 判定定位功能關閉, 定位訊號中斷與寫入失敗三種異常的開始與結束, 使同一次異常只發出一則異常通知 | 無 |
| `RecordingStatus` | 行程內共享的狀態, 提供錄製的狀態, 點序列, 錄製的資訊, 異常與接續錄製的原檔 ([§4.1.2](#sec-4-1-2)). 唯一的寫入者為 `RecordingSession` 與 `RecordingService` | 無 |

## <a id="sec-1-4"></a>1.4 影片製作服務

影片製作服務依 AD-15 的步驟製作一部影片, 其模組如[表 1-4](#tab-1-4).

> <a id="tab-1-4"></a><small>表 1-4. 影片製作服務的模組</small>

| 模組 | 職責 | 依賴的模組 |
|---|---|---|
| `VideoService` | 前景服務. 接收命令 ([§4.1.3](#sec-4-1-3)), 持有喚醒鎖, 以 `VideoProducer` 製作影片, 發出製作進度, 完成與失敗的通知, 把進度寫入 `VideoStatus`, 把製作中的紀錄與結果寫入設定項的檔案 ([§2.11](#sec-2-11)). 同一時間只製作一部影片 | `VideoStatus`, `AppSettings`, `VideoProducer`, `PhotoAlbum`, `PhotoReader` |
| `VideoProducer` | 依 AD-15 的順序製作一部影片, 分配執行緒 ([§7.4](#sec-7-4)), 計算進度 | `VideoSnapshot`, `VideoTimeline`, `VideoScene`, `TerrainMeshBuilder`, `VideoRenderer`, `VideoEncoder`, `PlaceIndex`, `DemElevation`, `PhotoAlbum`, `PhotoReader` |
| `VideoSnapshot` | 製作開始時, 把錄製軌跡, 選取的照片檔與照片的描述存入專屬空間的影片暫存區 ([§3.4](#sec-3-4)) | `PathStore`, `PhotoAlbum`, `PhotoReader`, `AppPaths` |
| `TerrainMeshBuilder` | 經高程與統計計算元件取得高程網格, 建成 3D 網面; 經地圖繪製元件取得地形圖貼圖 | `ElevationGrid`, `MapImageRenderer`, `DemElevation` |
| `VideoTimeline` | 影片的分段, 照片出現的時刻與秒數, 以及影片的全長 ([§5.12.1](#sec-5-12-1)). "製作影片" 對話框以它計算全長 | 無 |
| `VideoScene` | 繪製之前決定的全部內容, 即 3D 網面, 視角, 統計數據與疊在地形上的文字, 並依格提供時刻與視角 | `TerrainMeshBuilder`, `VideoCameraPlanner`, `VideoOverlay`, `VideoTimeline`, `VideoSnapshot`, `TraceStatsCalculator`, `DemElevation` |
| `VideoOverlay` | 每一格疊在地形上的圖片的位置, 大小與不透明度, 即山頭的名稱, 起點與終點的旗幟, 指北針, 文字, 照片與照片的描述 ([§5.12.4](#sec-5-12-4)) | `PhotoCaption`, `VideoTimeline`, `VideoSnapshot` |
| `PhotoCaption` | 照片的描述的換行與字級, 以及照片可以使用的高度 ([§5.12.1](#sec-5-12-1)) | 無 |
| `VideoCameraPlanner` | 依錄製軌跡與 3D 網面, 在繪製之前決定每一格的視角 ([§5.12.2](#sec-5-12-2)) | `TerrainMeshBuilder`, `GeoMath` |
| `VideoRenderer` | 以 OpenGL ES 逐格繪製 3D 地形, 錄製軌跡與 `VideoOverlay` 提供的圖片, 直接繪入編碼器的輸入面 | 無 |
| `VideoEncoder` | 以 Android 內建的硬體編碼器與 MP4 封裝器寫成影片暫存檔 | 基礎模組 |
| `VideoStatus` | 行程內共享的狀態, 提供製作中的錄製軌跡, 進度, 完成的檔案與失敗原因. 唯一的寫入者為 `VideoService` | 無 |

## <a id="sec-1-5"></a>1.5 共用元件與座標換算工具

表 1-5 列出系統架構分析表 2-1 的九個共用元件, 以及一個架構未列的共用模組群, 即**座標換算工具**. 座標換算工具負責座標格式的解析與顯示, TWD97 與 TWD67 的換算, 以及距離與折線的幾何計算; 它不讀寫任何資料, 不屬於任何元件.

> <a id="tab-1-5"></a><small>表 1-5. 共用元件的模組</small>

| 元&#8288;件&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 模組 | 職責 | 依賴的模組 |
|:---|:---|:---|:---|
| 地圖繪製元件 | `RudyMapView` | 嵌入地圖畫面的可旋轉地圖檢視. 依 `MapDataManifest` 開啟底圖, 地圖樣式與高程資料, 繪製地形圖與地形陰影, 並提供標示層的圖磚; 地圖資料清單更換時改開新版 | `MapDataManifest`, `MapDataHealth`, `MarkingTheme`, `ParallelShading` |
| 地圖繪製元件 | `ParallelShading` | 以多個處理器核心計算高程檔的地形陰影, 供 `RudyMapView` 使用 ([§5.9](#sec-5-9)) | 無 |
| 地圖繪製元件 | `MapCamera`, `MapProjection` | 地圖的中央, 縮放與角度, 以及它與畫面座標的換算, 供地圖檢視與疊圖共用 | 無 |
| 地圖繪製元件 | `MapImageRenderer` | 不經畫面, 把指定範圍與縮放的地圖逐圖磚繪製並拼成一張圖片, 供存成圖片與影片的貼圖 | `MapDataManifest`, `MapDataHealth` |
| 地圖繪製元件 | `MarkingTheme` | 由已安裝的地圖樣式取出只含步道, 階梯與道路的標示層樣式, 供地圖畫面繪製標示層 | `MapDataManifest`, `MapDataHealth` |
| 地圖繪製元件 | `LabelOverlay` | 在畫面座標畫出地名與圖示, 使其在旋轉時保持正立, 並在縮放時維持大小 | `RudyMapView` |
| 地圖繪製元件 | `SymbolIdentifier`, `SymbolTable`, `SymbolIcon` | 依點選處查詢底圖的地物, 以隨 App 安裝的對照表取得符號的中文名稱, 繪製符號的圖示 | `MapDataManifest`, `MapDataHealth`, `GeoMath` |
| 路線疊圖元件 | `PathPainter` | 路線與標記的畫法本體, 在給定的投影與縮放下畫到任一個 Canvas, 供地圖檢視與圖片共用 | `PathScene`, `SlopeScale`, `GeoMath` |
| 路線疊圖元件 | `PathScene` | 路線在某一縮放下的幾何, 包括平滑, 重複經過的次數與坡度分段 | `SlopeSampler`, `GeoMath` |
| 路線疊圖元件 | `PathOverlayLayer` | 把已開啟的路線, 編輯中的規劃路線, 量測的路線與錄製中的錄製軌跡, 依疊放順序以 `PathPainter` 畫在 `RudyMapView` 上 | `PathPainter`, `PathScene`, `RudyMapView`, `SlopeSampler`, `DemElevation`, `MapDataManifest` |
| 路線計算元件 | `RouteCalculator` | 在背景執行緒以 BRouter 計算兩點之間的路線, 可以取消, 每段的時限為 60 秒; 依路網資料的標籤判定艱難路線, 只在使用者把點加在其上時經過; 判定準心附近沒有路 | `MapDataManifest`, `MapDataHealth`, `GeoMath` |
| 高程與統計計算元件 | `DemElevation` | 依 `MapDataManifest` 開啟高程資料, 查詢一點的海拔, 區分涵蓋範圍外與無法讀取 | `MapDataManifest` |
| 高程與統計計算元件 | `SlopeSampler`, `SlopeScale` | 沿路線每 30 m 取樣坡度, 坡度的分級與顏色 | `DemElevation` |
| 高程與統計計算元件 | `TraceStatsCalculator` | 距離, 爬升與下降, 上坡與下坡里程, 海拔, 時間與速度, 剖面圖的取樣 | `DemElevation`, `GeoMath` |
| 高程與統計計算元件 | `ElevationGrid` | 依範圍與間距產生影片 3D 地形所用的高程網格 | `DemElevation` |
| 高程與統計計算元件 | `ElevationSource` | 依路線的位置判定高程資料的原始提供者, 供圖片與影片的來源標示 ([§5.11](#sec-5-11)) | 無 |
| 地點索引元件 | `PlaceIndex`, `PlaceIndexBuilder`, `PlaceIndexStore` | 掃描底圖建立地點索引 ([§2.6](#sec-2-6)), 比對底圖版本, 在背景重建 | `MapDataManifest` |
| 地點索引元件 | `PlaceSearch` | 地點搜尋的比對, 排序與筆數上限 | `PlaceIndex`, `CoordinateFormat` |
| 地點索引元件 | `NearestSettlement` | 直接讀取底圖, 查詢一個座標鄰近的行政區名稱, 不需要地點索引 | `MapDataManifest`, `GeoMath` |
| 地點索引元件 | `ProfilePlaces` | 判定路線經過的地點, 以及它們在路線上的位置 | `PlaceIndex`, `GeoMath` |
| 定位元件 | `GpsSource` | 行程內唯一的定位來源. 依持有者的要求開啟或關閉衛星與網路定位, 提供定位, 衛星狀態與手機定位功能的開關 | 無 |
| 定位元件 | `HeadingProvider` | 以方向感測器提供手機朝向的方向; 手機沒有方向感測器時不提供 | `GpsSource` |
| 路線檔案存取元件 | `PathStore` | 列出, 讀取, 寫入, 改名與刪除路線子資料夾中的路線檔案; 名稱重複的檢查; 接續錄製中的原檔的鎖定; 加入與移除照片的紀錄, 寫入照片的描述. 路線子資料夾唯一的寫入者 | `TraceCodec`, `SafeWrite`, `JiudgeDirs`, `MediaScan` |
| 路線檔案存取元件 | `TraceCodec` | 路線檔案格式 ([§2.1](#sec-2-1)) 的讀取與序列化, 包括舊版格式的讀取 | 無 |
| 路線檔案存取元件 | `GpxImporter` | 解析 GPX 檔, 依 [§4.4](#sec-4-4) 轉換為路線 | 無 |
| 路線檔案存取元件 | `GpxExporter` | 依 [§4.5](#sec-4-5) 把路線寫成 GPX 1.1 | `DemElevation` |
| 相簿照片元件 | `PhotoAlbum` | 行程內唯一查詢媒體資料庫中的照片者 ([§4.3.4](#sec-4-3-4)). 判定照片是否由相機拍攝, 取得拍攝時刻, 依檔名與拍攝時刻尋找照片, 列出指定期間內拍攝的照片 (AD-20). 查詢與 EXIF 的讀取經介面 `PhotoMedia` 進行, 使判定的規則可以單元測試 | `PhotoMedia` |
| 相簿照片元件 | `PhotoMedia` | `PhotoAlbum` 所需的媒體資料庫查詢與 EXIF 讀取的介面, 只供 `PhotoAlbum` 使用. `MediaStorePhotos` 以 Android 的媒體資料庫實作它 ([§4.3.4](#sec-4-3-4)) | `JiudgeDirs` |
| 相簿照片元件 | `PhotoReader` | 讀取相簿中的照片檔與影片快照中的照片檔, 依需要的大小解碼並轉正 ([§5.4.4](#sec-5-4-4)). 不修改相簿中的照片 (AD-19) | 無 |
| 剖面圖繪製元件 | `ProfileChartPainter` | 剖面圖與其上地點的畫法本體, 畫到任一個 Canvas, 供統計畫面與圖片共用 | `SlopeScale`, `ProfilePlaces` 的 `ProfileMark`, 路線疊圖元件的 `OverlayColors` |
| 剖面圖繪製元件 | `ElevationProfileChart` | 統計畫面上的剖面圖, 處理縮放, 平移與游標的手勢, 以 `ProfileChartPainter` 繪製 | `ProfileChartPainter` |
| 座標換算工具 | `CoordinateFormat` | 座標格式的解析與顯示 (PES §4.4) | `Twd97`, `Twd67` |
| 座標換算工具 | `Twd97`, `Twd67` | WGS84 與 TWD97, TWD67 二度分帶座標的換算 | 無 |
| 座標換算工具 | `GeoMath` | 兩點的距離與方位, 點到折線的距離, 沿折線的內插 | 無 |

## <a id="sec-1-6"></a>1.6 基礎模組

基礎模組提供儲存的位置, 設定與地圖資料清單等各單位共用的資料存取, 不依賴任何其他模組.

基礎模組如[表 1-6](#tab-1-6).

> <a id="tab-1-6"></a><small>表 1-6. 基礎模組</small>

| 模組 | 職責 |
|---|---|
| `JiudgeApp` | `Application` 的子類別, 行程啟動時第一個執行的程式. 初始化 mapsforge 的圖形工廠, 執行 `ProcessStartup` |
| `ProcessStartup` | 行程啟動時, 在任何單位開始工作之前轉換先前版本的資料, 清除殘留的暫存, 刪除不再使用的版本資料夾, 複製路線計算的設定檔, 把上一個行程中斷的影片製作記為失敗. 其後不使任何單位等待, 刪除先前版本的照片複本 ([§7.1](#sec-7-1)) |
| `LegacyMapData`, `LegacyRecording`, `LegacyPhotoCopies`, `StartupCleanup` | `ProcessStartup` 的各項工作, 分別為先前版本的地圖資料的轉換, 先前版本的錄製暫存檔的轉換, 先前版本的照片複本的刪除, 以及暫存與舊版本資料夾的清除. 只由 `ProcessStartup` 呼叫 |
| `AppPaths` | 專屬空間各資料夾與檔案的位置 ([§3.4](#sec-3-4)) |
| `JiudgeDirs` | Jiudge 資料夾與三個子資料夾的位置, 不存在時建立; 另提供先前版本的 `paths/` 與 `photos/` 的位置, 不建立它們 ([§3.1](#sec-3-1)) |
| `SafeWrite` | 以暫存名稱寫入, 完成後以改名方式取代目標 (AD-17); 暫存名稱的判定 ([§3.3](#sec-3-3)) |
| `MediaScan` | 對寫入或改名完成的檔案通知媒體掃描 ([§3.5](#sec-3-5)) |
| `AppSettings` | 設定項 ([§2.7](#sec-2-7)) 的讀寫 |
| `MapDataManifest` | 地圖資料清單與待套用的清單 ([§2.4](#sec-2-4)) 的讀寫, 套用, 以及通知讀取地圖資料的模組改讀新版 |
| `MapDataHealth` | 地圖資料無法讀取的紀錄 ([§2.5](#sec-2-5)) 的讀寫 |
| `PathSummaryCache` | 檔案清單的摘要快取 ([§2.9](#sec-2-9)) 的讀寫 |
| `openFolder` | 以手機的檔案管理程式開啟共用儲存空間中的資料夾 ([§4.3.1](#sec-4-3-1)) |
| `ShareProvider` | Jiudge 的內容提供者, 把分享的檔案交給接收的 App 讀取 ([§4.3.3](#sec-4-3-3)) |

各單位共用的型別 `ErrorCode`, `JiudgeException`, `PathKind` 與 `VideoResult` 與基礎模組放在同一個目錄, 使共用元件, 服務與主 Activity 皆可引用.

## <a id="sec-1-7"></a>1.7 依賴的方向

模組之間依下列方向依賴, 反方向的呼叫一律不允許:

1. 主 Activity 的模組依賴共用元件, 基礎模組, 三個服務的命令入口與三個共享狀態 (`DownloadStatus`, `RecordingStatus`, `VideoStatus`). 另依賴下載服務的 `DownloadSpace` 與 `DownloadText`, 以及影片製作服務的 `VideoTimeline`, 使畫面顯示的空間, 進度的文字與影片的全長和服務實際採用的相同.
2. 三個服務依賴共用元件, 基礎模組與訊息文字 `Messages`. 服務之間互不依賴.
3. 共用元件依賴其他共用元件, 座標換算工具與基礎模組, 不依賴任何單位.
4. 座標換算工具與基礎模組不依賴其他模組.

會形成循環的三處, 以下列方式打破:

- 服務須回報結果給主 Activity, 主 Activity 須命令服務. 命令以 intent 送給服務 ([§4.1](#sec-4-1)), 結果寫入該服務的共享狀態, 由主 Activity 訂閱. 服務的程式不引用主 Activity 的任何模組; 通知點選後開啟的 `PendingIntent` 只以類別名稱指向 `MainActivity`.
- 接續錄製中的原檔不得被改名或刪除, 而改名與刪除由主 Activity 經 `PathStore` 進行. 錄製服務開始接續錄製時經 `PathStore` 鎖定原檔, 結束時解除; `PathStore` 拒絕對鎖定的檔案改名或刪除 ([§4.2.7](#sec-4-2-7)). `PathStore` 因此不必引用錄製服務.
- 套用新版的地圖資料由主 Activity 進行, 讀取地圖資料的模組須改讀新版. `MapDataManifest` 以 `StateFlow` 提供目前清單的世代編號, 讀取地圖資料的模組訂閱它並自行重新開啟 ([§4.2.1](#sec-4-2-1)), `MapDataManifest` 不引用這些模組.

# <a id="sec-2"></a>2. 資料模型與格式

本章規定 Jiudge 保存的每一種資料. 使用者資料只有路線檔案 ([§2.1](#sec-2-1)), 存於 Jiudge 資料夾. 路線上的照片留在手機的相簿, 路線檔案只保存照片的紀錄與描述 (AD-19). 其餘皆存於專屬空間, 包括錄製暫存檔 ([§2.2](#sec-2-2)), 規劃草稿 ([§2.3](#sec-2-3)), 地圖資料清單 ([§2.4](#sec-2-4)), 無法讀取的紀錄 ([§2.5](#sec-2-5)), 地點索引 ([§2.6](#sec-2-6)), 設定項 ([§2.7](#sec-2-7)), 已開啟路線的清單 ([§2.8](#sec-2-8)), 摘要快取 ([§2.9](#sec-2-9)), 續傳紀錄 ([§2.10](#sec-2-10)), 待告知的結果 ([§2.11](#sec-2-11)) 與待匯入的 GPX 副本 ([§2.12](#sec-2-12)). 各資料的位置見[第 3 章](#sec-3).

本章的通則如下:

- 時刻一律以 UTC 的 epoch 毫秒 (自 1970-01-01T00:00:00Z 起的毫秒數) 保存, 型別為 64 位元整數. 顯示時才換為手機的時區.
- 緯度與經度為 WGS84 的十進位度數, 寫入時四捨五入至小數 7 位.
- 以 JSON 寫成的檔案皆為 UTF-8, 不含 BOM.
- 專屬空間中由一個檔案構成的資料, 皆以 `SafeWrite` 先寫入暫存名稱再改名取代 ([§3.3](#sec-3-3)), 寫入途中被中斷時舊檔維持完整. 例外有兩項, 錄製暫存檔以逐行附加的方式寫入 ([§2.2](#sec-2-2)), 設定項與待告知的結果由 Android 的 SharedPreferences 寫入 ([§2.7](#sec-2-7)).

## <a id="sec-2-1"></a>2.1 路線檔案

路線檔案為 JSON Lines 格式, 副檔名 `.jsonl`. 第一行為**檔頭**, 描述整個檔案; 之後每一行為一筆獨立的 JSON 物件, 稱為**紀錄**, 以欄位 `k` 標示紀錄的種類. 每行以 `\n` 結尾. 逐行的格式使錄製暫存檔可以逐點附加 ([§2.2](#sec-2-2)), 並使寫入中斷而不完整的最後一行可以單獨捨棄.

本版的格式版本為 5. 規劃路線與錄製軌跡的檔案格式完全相同. 路線檔案只由 `TraceCodec` 讀取與序列化, 只由 `PathStore` 寫入.

### <a id="sec-2-1-1"></a>2.1.1 檔頭

檔頭的欄位如[表 2-1](#tab-2-1).

> <a id="tab-2-1"></a><small>表 2-1. 路線檔案的檔頭</small>

| 欄&#8288;位&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 型&#8288;別&numsp; | 值域 | 必&#8288;填&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 意義 | 寫入與讀取 |
|:---|:---|:---|:---|:---|:---|
| `v` | 整數 | 1 至 5 | 必填 | 格式版本. 本版寫入 5 | 寫入: 每次寫入檔案. 讀取: `TraceCodec` 依版本選擇讀法 |
| `name` | 字串 | 去除前後空白後 1 至 50 字 ([§4.2.7](#sec-4-2-7)) | 必填 | 規劃路線或錄製軌跡的名稱 | 寫入: 儲存, 匯入, 改名. 讀取: 檔案管理畫面, 地圖, 名稱重複的檢查 |
| `createdAt` | 時刻 | 大於 0 | 必填 | 加入時間 (PES 表 11-5), 即第一次儲存或匯入的時刻. 改名, 編輯後存檔與接續錄製後儲存皆沿用原值 | 寫入: 第一次儲存或匯入. 讀取: 檔案管理畫面的排序, 活動日期, 檔名 ([§3.2](#sec-3-2)) |
| `origin` | 字串 | `jiudge`, `import` | 選填, 預設 `jiudge` | `jiudge` 表示由 Jiudge 規劃或錄製, `import` 表示由 GPX 檔匯入 | 寫入: 第一次儲存或匯入; 之後沿用. 讀取: 檔案管理畫面的 "匯入" 註明 |
| `rev` | 字串 | 8 個小寫十六進位字元 | 必填 | 這一次寫入的版次. `PathStore` 每次寫入檔案時隨機產生 | 寫入: 每次寫入檔案. 讀取: 錄製的恢復檢查 ([§2.2](#sec-2-2)) |

先前版本寫入的檔頭另有 `recId`, 用於連結照片複本. 它不再使用, 讀取時忽略, 檔案被重新寫入時不寫出.

種類不記於檔案, 只由檔案所在的子資料夾決定 ([§3.1](#sec-3-1), PES §6.1), 使用者搬移檔案即改變種類. 活動日期 (PES 表 11-5) 不另存. 錄製軌跡為第一筆帶 `t` 的 `pt` 的時刻, 沒有任何 `t` 時為 `createdAt`; 規劃路線為 `createdAt`.

路線檔案不含絕對路徑, 裝置的識別資訊, 以及依地圖版本而變的資料 (例如海拔與坡度), 使複製到其他手機後內容仍然成立 (PES §6.5). 海拔與坡度於讀取後由高程資料計算.

### <a id="sec-2-1-2"></a>2.1.2 紀錄

紀錄的種類如[表 2-2](#tab-2-2). 各種類的欄位依序列在其後.

> <a id="tab-2-2"></a><small>表 2-2. 路線檔案的紀錄種類</small>

| `k` | 意義 |
|---|---|
| `sec` | 一個不相連的部分的開始. 錄製的內容中, 一個部分即一個錄製區段 |
| `pt` | 一點 |
| `end` | 前一個部分暫停或結束的時刻 |
| `photo` | 一張照片 |
| `hide` | 一個由剖面圖移除的地點 (PES §8.4) |

```kotlin
// 一點. t 為定位的時刻, 沒有時間時省略. src 為 "net" 時是網路定位的點, 省略時為衛星定位, 匯入或規劃的點.
// wpt 為 "plan" 表示這是規劃時放下的點, 通往它的路段可以用 "取消一點" 移除; "fixed" 表示它是不能移除的路段的終點.
{"k":"pt", "lat":Double, "lon":Double, "t":Long /* 選填 */, "src":"net" /* 選填 */, "wpt":"plan"|"fixed" /* 選填 */}

// 一個部分的開始. 其後至下一個 sec 之前的 pt 屬於此部分.
{"k":"sec"}

// 目前的部分在時刻 t 暫停或結束.
{"k":"end", "t":Long}

// 一張照片, 以 file 與 t 識別. file 為照片在相簿中的檔名 (媒體資料庫的 DISPLAY_NAME, 含副檔名), t 為拍攝時刻 (§5.4.1).
// desc 為描述, 1 至 60 字, 不含換行. 沒有描述時省略.
{"k":"photo", "file":String, "t":Long, "desc":String /* 選填 */}

// 由剖面圖移除的地點, 以名稱, 類別與位置辨識. kind 為地點索引的類別代碼 (§2.6).
{"k":"hide", "name":String, "kind":String, "lat":Double, "lon":Double}
```

各紀錄由下列模組寫入與讀取:

- `sec` 與 `pt` 由 `PlanEditor` 在儲存時, `ImportCoordinator` 在匯入時經 `PathStore` 寫入, 錄製的內容由 `RecordingJournal` 在錄製中附加, 由錄製服務在儲存時經 `PathStore` 寫入; 由 `OpenedPaths`, `PlanEditor`, `StatsScreenState`, `ExportCoordinator` 與 `VideoSnapshot` 讀取.
- `pt.t` 由 `RecordingJournal` 寫入定位的時刻, 由 `ImportCoordinator` 寫入 GPX 的時刻; `PlanEditor` 規劃的點沒有 `t`. `pt.src` 由 `RecordingJournal` 依定位的來源寫入, 其他寫入者不寫. `pt.wpt` 由 `PlanEditor` 寫入, 舊版檔案轉換時產生 ([§2.1.3](#sec-2-1-3)). 檔案被重新寫入時 `t`, `src` 與 `wpt` 照原樣寫回.
- `end` 的寫入者與錄製的 `pt` 相同, 由 `TraceStatsCalculator` 經 `StatsScreenState` 與 `VideoSnapshot` 讀取.
- `photo` 由 `RecordingJournal` 在錄製中偵測到照片時附加, 儲存時經 `PathStore` 寫入路線檔案; 製作影片前搜尋到的照片由 `ExportCoordinator` 經 `PathStore` 加入. `photo.desc` 由 `PhotoDescriptionEditor` 在使用者儲存描述時寫入, 已儲存的路線經 `PathStore`, 本次錄製經 `RecordingJournal`. 照片與描述由 `PhotoLookup` (照片標記, 張數與照片檢視畫面), `ExportCoordinator` 與 `VideoSnapshot` 讀取.
- `hide` 由 `StatsScreenState` 經 `PathStore` 寫入; 由 `ProfilePlaces` 經 `StatsScreenState` 與 `ExportCoordinator` (存成圖片) 讀取.

紀錄依下列規則排列與解讀:

- `sec`, `pt`, `end` 與 `photo` 依寫入的順序排列. 第一筆 `pt` 之前沒有 `sec` 時, 視為以一個 `sec` 開始. 沒有任何 `pt` 的部分在讀取時捨棄. 每個部分是一個不相連的部分 (PES §6.1). 部分之後沒有 `end` 時, 該部分的結束時刻視為它最後一個帶 `t` 的點的時刻 (PES §8.1).
- 路段的分界為每個部分的第一點, 帶 `wpt` 的點, 以及每個部分的最後一點. 最後一點沒有 `wpt` 時視為 `fixed`. 第一點沒有 `wpt` 時不能移除. 匯入與錄製的內容因此不需要 `wpt`, 搬到規劃路線子資料夾後整段為不能移除的路段, 可在其後加點.
- `photo` 紀錄的照片是否顯示, 依相簿中是否找得到它決定 ([§5.4.3](#sec-5-4-3)). 找不到時, 該筆紀錄不顯示也不計入張數, 但仍為路線的內容, 讀取與改寫時一律保留, 照片回到手機上時即再次顯示 (PES §9.8). 只有使用者從軌跡移除照片時才刪除紀錄.
- `file` 與 `t` 皆相同的 `photo` 紀錄為同一張照片, 讀取時只保留最後一筆. `desc` 中的換行與控制字元於讀取時換為空白, 去除前後的空白後為空字串時視為沒有描述. 超過 60 字的描述照原樣保留與顯示.
- `hide` 於使用者在統計畫面移除地點時寫入, 復原時刪除, 編輯後儲存與接續錄製後儲存時照原樣保留 (PES §8.4). 地點的比對規則見[第 5 章](#sec-5).
- 讀取時, 單一行無法解析為 JSON, 或已知種類的紀錄缺少必填的欄位時, 捨棄該行, 其餘照常讀取. 寫入中斷而不完整的最後一行因此被捨棄.
- 超出值域的座標視為缺少該欄位. 寫入時經緯度取小數 7 位. `wpt` 為 `plan` 與 `fixed` 以外的值時視為沒有.
- 未知種類的紀錄, 讀取時保留其原文, 檔案被重新寫入時 (改名, 移除或復原地點, 加入或移除照片, 編輯描述, 編輯後儲存, 接續錄製後儲存) 依原順序附在已知紀錄之後寫回. 較早的版本寫入的 `place` 紀錄 (自行加入的地點) 視為未知種類, 不標示於剖面圖, 其原文同樣保留. 已知種類中的未知欄位不保留.

不論檔案位於哪一個路線子資料夾, 改寫皆不遺失資料. 改名, 移除或復原地點, 加入或移除照片, 編輯描述, 編輯後存檔與另存新檔, 規劃草稿的寫入與恢復, 以及接續錄製後儲存, 皆保留全部的點, `t`, `src`, `wpt`, 各部分與其 `end`, `photo` 與其描述, `hide` 與未知紀錄, 使用者自己移除的除外. 在相簿中找不到的照片, 其紀錄同樣保留. 另存新檔寫成的檔案含原檔全部的 `photo` 紀錄, 之後兩個檔案各自改變.

### <a id="sec-2-1-3"></a>2.1.3 無法讀取的檔案與舊版格式

下列情形, 該檔案視為**無法讀取**, 不列入檔案清單, 並計入檔案管理畫面顯示的無法讀取的檔案數 (PES §6.1):

- 第一個可以解析的行不是有效的檔頭, 即缺少 `name` 或 `createdAt`, 或 `v` 不在 1 至 5 之間. `v` 大於 5 的檔案由較新版的 Jiudge 寫成, 本版不讀取, 以免改寫時遺失新版的內容.
- 檔頭有效, 但沒有 `pt`, 也沒有先前版本的 `seg`.
- 檔案無法開啟或讀取時發生錯誤.

格式版本 1 至 4 由先前的 Jiudge 寫成. 版本 4 與版本 5 有下列兩項差異, 其餘相同:

- 版本 5 的 `photo` 新增選填的 `desc`. 讀取時不論版本, 沒有 `desc` 的紀錄皆視為沒有描述.
- 版本 4 的檔頭可能有 `recId`, 版本 5 不再寫出 ([§2.1.1](#sec-2-1-1)).

較舊的 Jiudge 不讀取版本 5 的檔案, 把它計入無法讀取的檔案數. 它因此不會改寫這種檔案, 照片的紀錄與描述不致遺失.

版本 3 的 `sec`, `pt`, `end`, `photo` 與 `hide` 紀錄照原樣讀取. 規劃的內容以下列兩種紀錄表示, 讀取時轉為版本 5 的內容:

- `wpt`, 欄位為 `i` (0 起), `lat` 與 `lon`, 為規劃時放下的點.
- `seg`, 欄位為 `i`, `pts` (含兩端的折線), 選填的 `origin` (`import` 為匯入的路段) 與 `gap` (本段與前一段不相連).

轉換依下列規則:

- `wpt` 與 `seg` 各依 `i` 排序. 第一段與帶 `gap` 的段開始一個新的部分. 段的終點成為帶 `wpt` 的點, Jiudge 規劃的段標 `plan`, 匯入的段標 `fixed`. 由 Jiudge 規劃的部分, 第一點標 `plan`.
- 中間缺少某個 `i` 的 `seg` (例如該行損毀) 時, 它前後的兩段視為不相連.
- `wpt` 的筆數須等於 `seg` 的筆數加上部分的數目, 不符時由各段的端點重建各點.
- 段的端點與對應的點座標有些微差距時, 以點的座標為準, 相鄰兩段的接點只保留一點. 這項改動不視為使用者的變更.
- 只有 `wpt` 而沒有 `seg` 的內容為只有一點的部分, 該點標 `plan`.

版本 1 與 2 另依下列規則讀取:

- 版本 1 的檔頭欄位 `type`, 以及版本 1 與 2 的 `app` 與 `appVersion`, 讀取時忽略. `pt.src` 的意義與版本 5 相同, 照原樣讀取.
- 沒有 `origin` 欄位. 有任一 `seg` 帶 `origin` 者視為 `import`, 其餘為 `jiudge`. 版本 2 的 `seg.origin` 任何非空值皆視為 `import`.
- 沒有 `gap` 欄位. 相鄰兩個匯入的路段, 前一段的最後一點與後一段的第一點不是同一個座標時, 後一段視為 `gap`. 版本 1 與 2 的 `wpt` 不含不相連的部分的起點, 因此讀取時捨棄 `wpt`, 改由各段的端點重建, 即每個部分的第一段的第一點, 以及每一段的最後一點, 依序成為各點. `wpt.name` 讀取時忽略.
- 沒有 `sec`, `end`, `photo`, `hide` 與 `rev`. 只有 `pt` 的檔案, 全部的點為一個部分.

舊版的檔案在讀取時不改寫. 它只在下次被寫入時以版本 5 寫成, 寫入方式為 [§3.3](#sec-3-3) 的暫存名稱與改名, 中斷時舊檔維持原狀.

## <a id="sec-2-2"></a>2.2 錄製暫存檔

錄製暫存檔存放錄製期間 (錄製中與已暫停) 的全部內容, 行程重新執行後據以恢復為已暫停 (AD-8). 同一時間最多一個. 唯一的讀寫者為錄製服務的 `RecordingJournal`.

錄製暫存檔使用路線檔案的格式與格式版本 ([§2.1](#sec-2-1)), 檔頭另有[表 2-3](#tab-2-3) 的欄位, 使恢復時不必讀取其他檔案. 本版於版本 5 新增檔頭的 `sourcePhotos` 與紀錄 `unphoto`. 版本 4 以下的錄製暫存檔恢復後繼續附加於原檔, 檔頭不改寫, 附加的紀錄依本節的規則. 檔頭的 `createdAt` 在新錄製時省略, 儲存時才以儲存的時刻寫入路線檔案; `rev` 不寫入錄製暫存檔.

> <a id="tab-2-3"></a><small>表 2-3. 錄製暫存檔檔頭的其他欄位</small>

| 欄&#8288;位&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 型&#8288;別&numsp; | 必&#8288;填&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 意義 | 寫入與讀取 |
|:---|:---|:---|:---|:---|
| `startedAt` | 時刻 | 必填 | 使用者開始本次錄製的時刻 | 寫入: 建立時. 讀取: "未儲存的錄製" 對話框的開始時刻, 新錄製的預填名稱 (PES §9.3) |
| `source` | 字串 | 接續錄製時必填 | 被接續的路線檔案的路線指稱 ([§3.1](#sec-3-1)) | 寫入: 建立時. 讀取: 儲存時取代的對象, 恢復後重新鎖定原檔 ([§4.2.7](#sec-4-2-7)) |
| `sourcePoints` | 整數 | 接續錄製時必填 | 複製自原檔的 `pt` 筆數, 即本次新增的點之前的點數 | 寫入: 建立時. 讀取: "不儲存" 的確認對話框與 "本次統計" 判定本次新增的範圍 |
| `sourcePhotos` | 整數 | 接續錄製時必填 | 複製自原檔的 `photo` 筆數. 檔案中前 `sourcePhotos` 筆 `photo` 來自原檔, 其餘為本次新增. 版本 4 以下的錄製暫存檔沒有這個欄位, 以第 `sourcePoints` 筆 `pt` 之後的第一個 `sec` 為界, 其前的 `photo` 來自原檔 | 寫入: 建立時. 讀取: 判定照片能否移除與編輯描述 ([§5.4.4](#sec-5-4-4)), 行程重新執行後亦同 |

錄製暫存檔依下列規則寫入:

- 新錄製時, 建立檔案, 寫入檔頭 (`name` 為 `startedAt` 依 [§5.13](#sec-5-13) 格式化的名稱, `origin` 為 `jiudge`) 與一筆 `sec`.
- 接續錄製時, 建立檔案, 寫入原檔的檔頭欄位 (`name`, `createdAt`, `origin`) 與原檔全部的內容 (舊版格式者先依 [§2.1.3](#sec-2-1-3) 轉換), 再寫入一筆 `sec`. 原檔位於錄製軌跡子資料夾; 原檔的點沒有 `t` 時照原樣保留. 檔案以暫存名稱寫成後才改名為正式的錄製暫存檔名, 因此恢復時看不到只複製了一半的檔案.
- 錄製中, 每個經 `FixGate` 判定寫入的點附加一筆 `pt`. 使用者暫停時附加 `end`, 時刻為按下 "暫停" 的時刻. 寫入失敗而轉為已暫停時, `end` 的時刻為失敗的時刻, 與失敗的那一筆一同保留在記憶體中. 繼續錄製時附加 `sec`. 偵測到照片時附加 `photo`.
- 錄製轉為已暫停之後才偵測到的照片, 附加 `photo` 失敗時同樣保留在記憶體中, 狀態不變, 也不告知 ([表 7-2](#tab-7-2)).
- 每次附加後, 即呼叫檔案描述子的同步 (`FileDescriptor.sync()`), 使已附加的內容在手機斷電時亦不遺失. 附加或同步失敗即為寫入失敗, 錄製轉為已暫停 (PES §9.5).
- 寫入失敗的點, `end` 與照片的紀錄依原順序保留在記憶體中. 之後的每一次附加, 不論內容為何 (繼續錄製的 `sec`, 照片, 描述, 移除或 `commit`), 皆先寫入全部保留的紀錄, 再寫入本次的紀錄, 以一次寫入與一次同步完成. 成功後才清空保留的紀錄. 描述與移除因此必定排在它們所指的照片之後.
- `RecordingJournal` 記住已確實寫入並同步的長度. 檔案比它長時, 多出的部分屬於失敗的寫入, 下一次附加之前先把檔案截回該長度, 使新的內容不接在不完整的一行之後. 截回失敗時, 本次附加亦失敗.

使用者編輯描述或移除照片時, 錄製暫存檔依下列規則附加紀錄, 不改寫已寫入的內容. 對象只有本次新增的照片, 原檔的照片在接續錄製期間不能改動 (PES §9.8):

- 編輯描述時, 附加一筆 `file` 與 `t` 相同而 `desc` 為新內容的 `photo`. 清空描述時, 該筆省略 `desc`. 讀取時後寫入者取代先前的一筆 ([§2.1.2](#sec-2-1-2)).
- 移除照片時, 附加 `{"k":"unphoto", "file":String, "t":Long}`. 讀取時, 它之前 `file` 與 `t` 相同的 `photo` 皆視為不存在. `unphoto` 只出現在錄製暫存檔, 儲存時不寫入路線檔案.
- 附加失敗時, 包括先行寫入保留的紀錄失敗時, 本筆不保留在記憶體中, 先前保留的紀錄仍保留, 描述與照片維持原狀, 並告知使用者 ([§5.4.5](#sec-5-4-5)). 錄製的狀態不變, 不視為寫入失敗, 因為沒有遺失任何點.

儲存之前, `PhotoWatcher` 先完成照片的最後一次查詢 ([§5.4.2](#sec-5-4-2)). 儲存與刪除依下列順序, 使任何一步中斷時都不會遺失點, 也不會使已儲存的錄製再被恢復:

1. 經 `PathStore` 以暫存名稱寫成完整的路線檔案, 檔頭帶新的 `rev`. 內容為錄製暫存檔的全部紀錄 (照片依上述規則合併), 加上記憶體中因寫入失敗而保留的紀錄; 錄製中而儲存時, 最後一個錄製區段補上一筆 `end`, 時刻為按下 "儲存" 的時刻. 恢復後未繼續錄製即儲存時不補 `end`, 使行程結束期間的時間不計入總時間 (PES 表 8-1). 這筆 `end` 只寫入路線檔案, 不附加到錄製暫存檔, 因此儲存失敗時錄製的狀態不變.
2. 在錄製暫存檔附加 `{"k":"commit", "file":目標的路線指稱, "rev":同上}` 並同步.
3. 把暫存名稱改名為目標檔名 (接續錄製時取代原檔). 接續錄製而名稱改變時, 目標檔名與原檔不同, 隨後刪除原檔. 原檔無法刪除時, 刪除新的檔案, 儲存失敗, 錄製的狀態不變.
4. 刪除錄製暫存檔.

"不儲存" 經確認後, 先停止 `PhotoWatcher`, 再刪除錄製暫存檔. 相簿中的照片不受影響 (PES §9.3).

收到 `recover()` 命令而狀態為未錄製時, `RecordingJournal` 依下列規則檢查錄製暫存檔. 開始或接續錄製之前同樣先檢查, 有可恢復的錄製時恢復它而不開始, 使它不被新的錄製取代:

- 錄製暫存檔不存在時, 錄製的狀態為未錄製.
- 最後一筆紀錄為 `commit`, 且有路線檔案的檔頭 `rev` 相同時, 儲存已完成, 刪除錄製暫存檔, 狀態為未錄製. 先檢查 `file` 所指的檔案, 不相符時再檢查其他路線檔案, 因為使用者可能已搬移它. 該次為接續錄製而名稱改變, 且原檔仍存在時, 先刪除原檔. `source` 所指的檔案的 `createdAt` 須與錄製暫存檔相同才視為原檔, 因為舊的指稱可能指向另一個同名的檔案.
- 本行程中已儲存或不儲存而無法刪除的錄製暫存檔, 以檔頭的 `startedAt` 辨識, 於本行程中不再恢復.
- 其餘情形, 讀取全部的紀錄 (`commit` 略過), 最後一行不完整時捨棄, 錄製的狀態恢復為已暫停. 下一次附加前, 檔案若不以 `\n` 結尾, 先補一個 `\n`.
- 錄製暫存檔的有效條件與路線檔案 ([§2.1.3](#sec-2-1-3)) 不同. 第一行可以解析為 JSON 物件, `v` 在 1 至 5 之間, 且有 `startedAt`, 即為有效; `createdAt` 可以省略, `name` 可以為空字串, 也可以沒有任何 `pt` (尚未寫入第一點).
- 檔頭不符合上述條件, 或檔案無法讀取時, 錄製暫存檔無從恢復, 改名為 `journal.broken.jsonl` 保留在原處, 狀態為未錄製, 並以 `RecordingStatus.isJournalBroken` 告知使用者 (PES §9.4). 下次出現無法解析的錄製暫存檔時取代它.

## <a id="sec-2-3"></a>2.3 規劃草稿

規劃草稿存放規劃路線編輯中尚未儲存的內容 (PES §5.2). 唯一的讀寫者為 `PlanEditor`. 草稿使用路線檔案的格式, 含 `sec`, `pt`, `end`, `photo`, `hide` 與未知紀錄; 檔頭的 `createdAt` 與 `rev` 省略, 另有[表 2-4](#tab-2-4) 的欄位.

> <a id="tab-2-4"></a><small>表 2-4. 規劃草稿檔頭的其他欄位</small>

| 欄&#8288;位&numsp;&numsp;&numsp;&numsp; | 型&#8288;別&numsp; | 必&#8288;填&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 意義 | 寫入與讀取 |
|:---|:---|:---|:---|:---|
| `source` | 字串 | 編輯既有規劃路線時必填 | 被編輯的路線檔案的路線指稱 ([§3.1](#sec-3-1)) | 寫入: 每次寫入草稿. 讀取: "繼續編輯" 後存檔時取代的對象, 以及 "放棄" 時恢復為已開啟的對象 |

草稿的 `name` 在新規劃時為空字串, 編輯既有規劃路線時為原名.

草稿依下列規則寫入與刪除:

- 進入編輯時不寫入. 每次加入一點而路線計算成功之後, 以及每次取消一點之後, 寫入整份草稿 (PES §5.2).
- 草稿存在即表示有未儲存的變更. 儲存成功或取消編輯時刪除草稿. 變更後的內容與原檔相同, 或沒有任何點時, 同樣刪除草稿. 草稿寫入失敗時不告知使用者, 編輯照常進行.
- 草稿的有效條件與路線檔案 ([§2.1.3](#sec-2-1-3)) 不同. 第一行可以解析為 JSON 物件, `v` 在 1 至 5 之間, 且版本 4 與 5 至少有一筆 `pt`, 版本 1 至 3 至少有一筆 `wpt`, 即為有效; `name` 可以為空字串, `createdAt` 可以沒有. 舊版的草稿依 [§2.1.3](#sec-2-1-3) 轉換.
- 行程啟動後進入地圖畫面時, 有效的草稿存在即顯示 "未儲存的規劃" 對話框, 返回鍵對它沒有作用. 草稿無效時, 刪除草稿, 並以限時訊息告知 (PES §5.2). 使用者在詢問草稿之前開始規劃或編輯時, 先詢問草稿, 使新的草稿不覆蓋它.
- 按 "繼續編輯" 時路網資料無法讀取, 不進入編輯, 草稿保留.
- 儲存失敗後再次開啟輸入名稱的對話框時, 名稱欄位顯示使用者先前輸入的名稱.
- `source` 所指的檔案已不存在 (包括已被搬到另一個路線子資料夾) 或無法讀取時, "繼續編輯" 後的儲存寫成新的規劃路線, 名稱照常檢查重複.

## <a id="sec-2-4"></a>2.4 地圖資料清單與待套用的清單

地圖資料清單記錄目前使用中的四項地圖資料各自的位置, 檔案, 大小與版本 (AD-11). 待套用的清單為格式相同的另一個檔案, 指向更新暫存區中已驗證的新版. 兩者只由 `MapDataManifest` 讀寫.

```kotlin
{
  "v": 1,
  "items": [                          // 0 至 4 筆, 每個項目最多一筆
    {
      "id": "basemap",                // basemap 底圖, theme 地圖樣式, dem 高程資料, routing 路網資料
      "dir": "mapdata/basemap-1766112000000",   // 相對於 {app} 的資料夾 (§3.4)
      "files": [{"path": "MOI_OSM_Taiwan_TOPO_Rudy.map", "size": 371717390}],  // path 相對於 dir
      "sources": [{"name": "MOI_OSM_Taiwan_TOPO_Rudy.map.zip", "lastModified": 1766112000000}],  // 自網站下載的檔案與其版本時刻 (§8.4)
      "label": "v2026.12.17"          // 只有 theme 有: 地圖版本 (PES §3.1), 安裝時由地圖樣式檔讀出
    }
  ]
}
```

各欄位依下列規則寫入與讀取:

- `items` 的項目由下載服務在該項下載, 驗證並安裝完成後加入或取代. 首次下載與補下載直接寫入地圖資料清單; 地圖更新只寫入待套用的清單, 其內容為現行清單以更新的項目取代後的結果.
- `dir` 與 `files` 由讀取地圖資料的模組 (`RudyMapView`, `MapImageRenderer`, `MarkingTheme`, `SymbolIdentifier`, `RouteCalculator`, `DemElevation`, `PlaceIndex`) 用來開啟檔案. `routing` 項目的 `files` 為四個路網資料檔與 `lookups.dat`; 路線計算的設定檔隨 App 安裝, 不列入.
- `files[].size` 由主 Activity 在行程啟動時比對. 任一項不在清單中, 任一檔案不存在或大小不符, 或該項被記錄為無法讀取 ([§2.5](#sec-2-5)) 時, 即顯示下載畫面, 只下載這些項目 (PES §3.1).
- `sources` 為該項自網站下載而有版本可言的檔案, `routing` 為四個路網資料檔四筆, 其餘各一筆. `lookups.dat` 的版本隨 BRouter 程式庫固定, 網站也不回應它的版本時刻, 因此不列入. `lastModified` 為下載時取得的版本時刻 ([§8.4](#sec-8-4), epoch 毫秒), 網站沒有回應時省略. `MapUpdateChecker` 逐筆與網站目前的版本時刻比對. 全部相同為已是最新版; 任一筆網站較新為有新版; 否則任一筆省略了 `lastModified` 即為無法確認版本 (PES 表 3-2).
- `label` 由關於對話框, 地圖更新對話框與狀態檢查畫面顯示. 地圖樣式檔中找不到版本時省略, 畫面顯示無法讀取 ([表 6-3](#tab-6-3)).

套用時, `MapDataManifest` 以改名方式用待套用的清單取代地圖資料清單, 並把世代編號加 1 ([§4.2.1](#sec-4-2-1)). 世代編號只存在記憶體, 不寫入檔案. 待套用的清單在行程重新執行後仍然存在, 下次啟動時由 `LaunchCoordinator` 套用 (PES §3.3).

地圖資料清單的檔案不存在時, 視為四項皆未安裝. 先前版本的 Jiudge 沒有地圖資料清單, 而以 `map/mapdata_versions.tsv` 記錄版本; 這時依 [§3.4](#sec-3-4) 的舊版位置檢查各項的檔案, 存在者以其現有的位置與大小寫成地圖資料清單, `sources[].lastModified` 取自 `mapdata_versions.tsv` 中同一項的值 (路網資料沒有紀錄而省略), 之後刪除 `mapdata_versions.tsv`. 檔案不存在者視為未安裝.

## <a id="sec-2-5"></a>2.5 地圖資料無法讀取的紀錄

底圖, 地圖樣式或路網資料在使用中無法讀取時, 讀取它的模組經 `MapDataHealth` 記錄該項 (AD-11, PES §3.1, §5.1). 紀錄存在專屬空間, 行程重新執行後仍然存在.

```kotlin
{"v": 1, "items": [{"id": "basemap", "dir": "mapdata/basemap-1766112000000"}]}
```

- `id` 為項目, `dir` 為記錄當時地圖資料清單中該項的資料夾. 同一項重複記錄時只保留一筆.
- 行程啟動時, `LaunchCoordinator` 讀取紀錄. `dir` 與目前地圖資料清單中該項的 `dir` 相同者, 視為該項不齊全. 不同者表示該項已重新下載或已套用新版, 該筆紀錄刪除.
- 高程資料無法讀取時不記錄. 高程資料無法讀取的行為由 PES 各節規定為顯示 "--" 等, 不要求重新下載.

## <a id="sec-2-6"></a>2.6 地點索引

地點索引為底圖衍生的 UTF-8 文字檔, 欄位以 Tab 分隔. 唯一的寫入者為 `PlaceIndexBuilder` (經 `PlaceIndexStore`), 讀取者為 `PlaceSearch`, `ProfilePlaces` 與 `VideoProducer`.

第一行為檔頭, 依序為下列五欄:

- `#jiudge-places`, 檔案的標記.
- 格式版本, 本版為 `3`.
- `mapSize=` 之後接底圖的位元組數.
- `mapMtime=` 之後接底圖的修改時刻 (epoch 毫秒).
- `count=` 之後接地點的筆數.

之後每行一個地點, 依序為名稱, 類別代碼, 海拔 (m, 整數; 底圖沒有海拔時為空字串), 緯度, 經度, 鄰近地名 (沒有時為空字串). 類別代碼為 `summit`, `volcano`, `valley`, `pass`, `waterfall`, `spring`, `hot_spring`, `trailhead`, `attraction`, `viewpoint`, `ruins` 十一種, 依序對應 PES 表 4-6 的山頭, 泥火山, 谷, 鞍部, 瀑布, 湧泉, 溫泉, 登山口, 景點, 觀景點, 遺址. 名稱與鄰近地名中的 Tab 與換行字元在寫入時換為空白.

下列任一情形成立時, 地點索引視為不存在, 由 `PlaceIndex` 在背景重建 (AD-12):

- 檔案不存在.
- 檔頭的標記或版本不符.
- `mapSize` 或 `mapMtime` 與目前地圖資料清單中的底圖不符.
- 實際的行數與 `count` 不符.
- 任一行的欄位數不是六.

建立中途被結束時, 未完成的內容只存在暫存名稱中 ([§3.3](#sec-3-3)), 正式的檔案仍為舊版或不存在, 不會被誤讀.

## <a id="sec-2-7"></a>2.7 設定項

設定項以 Android 的 SharedPreferences 保存, 檔名 `display_prefs` (與先前版本相同, 使更新安裝後各項設定維持不變, PES §2.2). 唯一的存取模組為 `AppSettings`. 各鍵如[表 2-5](#tab-2-5). 待告知的結果也存於此檔, 見 [§2.11](#sec-2-11).

> <a id="tab-2-5"></a><small>表 2-5. 設定項</small>

| 鍵 | 型別與值域 | 預設 | 意義 | 寫入 | 讀取 |
|---|---|---|---|---|---|
| `map_lat`, `map_lon` | 字串, 十進位度數 | 無 | 上次結束時地圖中心的位置 | `MapScreenState`, 主 Activity 進入 `onStop` 時 | `MapScreenState`, 啟動時. 不存在時顯示台灣本島全圖 (PES §4.1) |
| `map_zoom` | 字串, 縮放等級 (小數), 0 至 30 | 無 | 上次結束時的縮放 | 同上 | 同上 |
| `map_orientation` | 字串, `north_up`, `heading_up` | `north_up` | 地圖方向的模式 (PES 表 4-4) | `MapScreenState`, 切換時 | `MapScreenState`, 啟動時 |
| `show_slope` | 布林 | `false` | 坡度開關 | `MapScreenState`, 切換時 | `MapScreenState` (交給 `PathOverlayLayer`) |
| `show_trails_on_top` | 布林 | `false` | 步道在上開關 (PES §7) | 同上 | 同上 |
| `show_distance_markers` | 布林 | `true` | 里程開關 | 同上 | 同上 |
| `show_photo_markers` | 布林 | `false` | 照片開關 (PES §7) | `MapScreenState`, 切換時 | `MapScreenState` (交給 `PathOverlayLayer`), 啟動時與切換時 |
| `screen_orientation` | 字串, `auto`, `portrait`, `landscape` | `auto` | 畫面方向 (PES §11.2) | 設定對話框 | `MainActivity`, 啟動時與變更時 |
| `keep_screen_on` | 布林 | `false` | 錄製時螢幕保持開啟 | 設定對話框 | `MainActivity`, 錄製的狀態改變時 |
| `manager_kind` | 字串, `TRACK`, `PLAN` | `TRACK` | 檔案管理畫面最後選擇的分頁 | `FileManagerState`, 切換時 | `FileManagerState`, 開啟時 |
| `manager_sort` | 字串, `added`, `activity` | `added` | 檔案管理畫面的排序, 依加入時間或依活動日期 | 同上 | 同上 |
| `stats_axis` | 字串, `distance`, `time` | `distance` | 顯示時間與速度的路線的統計畫面最後選擇的橫軸 (PES §8.3) | `StatsScreenState`, 切換時 | `StatsScreenState`, 開啟顯示時間與速度的路線時 |
| `preflight_auto_shown` | 布林 | `false` | 首次下載完成後已自動開啟狀態檢查畫面 (PES §3.2) | `DownloadScreenState` 與 `LaunchCoordinator`, 開啟時; `ProcessStartup`, 四項皆可使用而任一項為先前版本所下載時 | `DownloadScreenState`, 下載完成時, 以及 `LaunchCoordinator`, 啟動時四項已齊全者; 為 `false` 時開啟狀態檢查畫面, 否則進入地圖畫面 |
| `perm_asked` | 字串集合, 權限名稱 | 空集合 | 已以系統的對話框要求過的權限 | `PermissionCoordinator`, 要求後 | `PermissionCoordinator`, 判定被拒且系統不再詢問時 ([§9.2](#sec-9-2)) |

值不在值域內或型別不符的鍵, 讀取時視為預設值. 地圖的位置與縮放寫入時四捨五入至小數 7 位. 解除安裝時設定項隨之刪除 (PES §2.2).

## <a id="sec-2-8"></a>2.8 已開啟路線的清單

已開啟路線的清單記錄已開啟的路線與其疊放順序, Jiudge 重新啟動後據以恢復 (PES §6.2). 唯一的讀寫者為 `OpenedPaths`.

```kotlin
{"v": 1, "paths": ["plans/上山-1766112000000.jsonl", "tracks/下山-1766198400000.jsonl"]}  // 由下層到上層
```

- 每個元素為路線指稱 ([§3.1](#sec-3-1)). 以指稱為鍵, 使名稱相同的兩個檔案 (PES §6.1) 可以分別開啟. 舊格式的值讀取時依 [§3.1](#sec-3-1) 換為路線指稱.
- `OpenedPaths` 在開啟, 關閉, 全部關閉, 改名 (以新的指稱取代), 刪除, 儲存 (編輯或錄製的結果成為最上層) 後寫入整份清單.
- 編輯中的既有規劃路線仍留在清單中, 編輯期間不顯示; 草稿被放棄或行程重新執行而沒有草稿時, 它照常恢復為已開啟. 接續錄製中的錄製軌跡在錄製期間自清單移出 (PES §9.2), 不儲存時放回原位置.
- 行程啟動時依序讀取各檔案. 不存在或無法讀取的檔案略過, 不顯示訊息, 並自清單移除. 沒有所有檔案存取權時不讀取, 清單維持不變, 待取得權限後再讀取 ([第 9 章](#sec-9)).
- 主 Activity 進入 `onResume` 時, 以及自其他畫面開啟檔案管理畫面時, `OpenedPaths.dropMissing` 把檔案已不在原處的路線自清單移除 (PES §6.2). 正在檢視它的照片時, 照片檢視畫面隨之關閉 ([§4.2.7](#sec-4-2-7)). 由統計畫面返回檔案管理畫面時不檢查, 因為移除地點可能使檔名改變, 而改名尚未通知 `OpenedPaths`. 沒有所有檔案存取權時不檢查.

## <a id="sec-2-9"></a>2.9 檔案清單的摘要快取

摘要快取記錄每個路線檔案在檔案管理畫面上顯示的摘要, 使開啟檔案管理畫面時不必讀取每個檔案的全部內容 (AD-5). 它可以隨時刪除, 刪除後由路線檔案重建, 不得成為資料的來源. 唯一的讀寫者為 `PathSummaryCache`, 呼叫者為 `FileManagerState`.

```kotlin
{
  "v": 2,
  "entries": {
    "plans/上山-1766112000000.jsonl": {    // 路線指稱
      "size": 123456, "mtime": 1766112000000,     // 判定是否失效的依據
      "readable": true,                          // false 表示無法讀取, 其餘欄位省略
      "name": "上山", "kind": "PLAN",            // kind 為 PLAN 或 TRACK, 依所在的子資料夾
      "origin": "jiudge", "createdAt": 1766112000000,
      "activityAt": 1766112000000,              // 活動日期
      "distanceM": 8123.4
    }
  }
}
```

開啟檔案管理畫面時, 以及改名, 刪除或操作失敗後, `FileManagerState` 以 `PathStore.scan` 掃描兩個路線子資料夾, 以及 `paths/` 中未能搬移的檔案 ([§3.1](#sec-3-1)) (略過暫存名稱). 指稱, 大小與修改時刻皆與快取相符者採用快取的摘要, 其餘讀取檔案產生摘要. 讀取時發生錯誤的檔案, 其結果在下次掃描時不沿用. 快取中已不存在的指稱刪除. 掃描結束後寫入整份快取. 快取無法解析, 或 `v` 不是 2 時視為空的快取.

## <a id="sec-2-10"></a>2.10 下載的續傳紀錄

下載中的檔案以 `<檔名>.part` 存放已下載的部分, 旁邊的 `<檔名>.part.meta` 為 UTF-8 文字, 第一行為該次下載的網址, 第二行為網站回應的 `ETag`, 沒有 `ETag` 時為 `Last-Modified`. 兩者位於更新暫存區或首次下載的暫存區 ([§3.4](#sec-3-4)), 只由 `Downloader` 讀寫.

- 續傳只在同一個鏡像站進行. 以 `Range` 要求 `.part` 之後的部分, 並以 `If-Range` 帶上 `.part.meta` 的第二行. 網站的檔案已改變時, 網站回傳完整的檔案, `Downloader` 從頭寫入.
- 有可續傳的 `.part` 時, 先嘗試它所屬的鏡像站, 再依[§8.1](#sec-8-1) 的順序嘗試其餘各站.
- 改用另一個鏡像站時 (`.part.meta` 的網址與本次不同), 從頭下載. `.part` 在該站回應檔案的內容之後才刪除, 因此各站皆無法連線時仍然保留. RudyMap 各鏡像站的 `ETag` 不同, 跨站以 `If-Range` 續傳必定不相符. 未採用以 `Last-Modified` 跨站續傳, 因為網站是否接受以 `Last-Modified` 作為 `If-Range` 的條件因伺服器而異.
- `.part` 存在而 `.part.meta` 不存在或為空時, 無法確認兩者一致, 刪除 `.part` 從頭下載.
- 下載完成並通過大小檢查後, `.part` 改名為正式的檔名, `.part.meta` 刪除. 大小不符時兩者皆刪除, 該項目視為失敗 (PES §3.2).
- 行程被結束時兩者保留, 下次開始同一項目的下載時續傳 (PES §3.2, §3.3).

## <a id="sec-2-11"></a>2.11 待告知的結果

本節的鍵記錄尚未告知使用者的影片製作結果, 存於設定項的檔案 ([§2.7](#sec-2-7)).

影片可能在 Jiudge 不在螢幕上時製作完成, 其結果須保留到使用者回來 (PES §10.4). 製作途中行程被結束時, `VideoService` 沒有機會寫入結果, 因此開始製作時先寫入製作中的紀錄, 由下一個行程據以判定失敗. 各鍵如[表 2-6](#tab-2-6).

> <a id="tab-2-6"></a><small>表 2-6. 待告知的結果</small>

| 鍵&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 型&#8288;別&#8288;與&#8288;值&#8288;域 | 預&#8288;設&numsp;&numsp; | 意義 | 寫入 | 讀取 |
|:---|:---|:---|:---|:---|:---|
| `video_active` | 字串 | 空字串 | 製作中的錄製軌跡的路線指稱, 空字串表示沒有製作中的影片 | `VideoService` 於開始製作時, 建立任何暫存之前寫入; 完成, 失敗或取消時清空 | `ProcessStartup`, 行程啟動時. 不為空字串即表示上一個行程在製作途中被結束, 把 `video_result` 寫為 `INTERRUPTED` 的失敗, 並清空本鍵 |
| `video_result` | 字串 | 空字串 | 尚未告知的影片製作結果, 為 `{"v":1, "file":String}` (完成, 匯出的檔名) 或 `{"v":1, "error":String}` (失敗, [§4.6](#sec-4-6) 的代碼) | `VideoService` 於製作完成或失敗時, 以及 `ProcessStartup` 於行程啟動時 (見 `video_active`) 寫入, 取代前一次的結果; 主 Activity 呈現後, 或使用者點選完成的通知時清空. 取消時不寫入 | 主 Activity, 進入 `onStart` 時, 以及在螢幕上而 `VideoStatus.state` 改變時 |

兩個鍵只經 `AppSettings` 的函數寫入. 寫入結果與清空 `video_active` 在同一次 `SharedPreferences.Editor.commit()` 中完成, 使兩者不會只完成其一. 寫入採用 `commit()` 而不採用 `apply()`, 因為後者在行程被結束時可能尚未寫入儲存裝置.

## <a id="sec-2-12"></a>2.12 待匯入的 GPX 副本

其他 App 開啟或分享給 Jiudge 的 GPX 檔, 在不能立即匯入時, `ImportCoordinator` 先把內容複製到專屬空間, 使來源 App 撤回讀取權限或行程被結束後仍能匯入 (PES §6.4). 不能立即匯入的情形見 [§6.4](#sec-6-4).

- 副本存為 `pending.gpx`, 旁邊的 `pending.json` 記錄 `{"v":1, "displayName":String}`, 即來源提供的檔名, 用於名稱欄的預填 (PES §6.4).
- 同一時間只保留一份. 新收到的檔案取代尚未匯入的舊副本.
- 匯入完成, 取消, 失敗, 使用者拒絕授予檔案存取權, 讀取中按返回鍵, 或改為直接匯入另一個檔案時, 刪除兩者. 主 Activity 每次建立後第一次進入地圖畫面時, 兩者存在即依 PES §6.4 匯入.
- 複製時超過 50 MB 或讀取失敗即停止複製, 不留下副本. 失敗的訊息 (PES §6.4) 在可以匯入的時機顯示, 下載畫面上立即顯示.

# <a id="sec-3"></a>3. 檔案與資料夾

Jiudge 的檔案分存兩區 (AD-4). Jiudge 資料夾存放使用者資料, 其子資料夾見 [§3.1](#sec-3-1), 其中的檔名見 [§3.2](#sec-3-2). 兩區共用的暫存名稱與啟動時的清除見 [§3.3](#sec-3-3), 專屬空間的配置見 [§3.4](#sec-3-4), 使寫入的檔案以 USB 連接電腦時可見的媒體掃描見 [§3.5](#sec-3-5).

## <a id="sec-3-1"></a>3.1 Jiudge 資料夾

Jiudge 資料夾位於手機公開儲存空間的 "文件" 資料夾之下, 即 `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)` 之下的 `Jiudge`. 以下以 `{jiudge}` 表示它. 其下有三個子資料夾, 先前版本另有一個照片子資料夾, 如[表 3-1](#tab-3-1).

> <a id="tab-3-1"></a><small>表 3-1. Jiudge 資料夾的子資料夾</small>

| 資&#8288;料&#8288;夾&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | PES&nbsp;&#8288;的&#8288;名&#8288;稱&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 內容 | 寫入的模組 |
|:---|:---|:---|:---|
| `{jiudge}/plans/` | 規劃路線子資料夾 | 規劃路線的路線檔案, 每條一個 | `PathStore` |
| `{jiudge}/tracks/` | 錄製軌跡子資料夾 | 錄製軌跡的路線檔案, 每條一個 | `PathStore` |
| `{jiudge}/exports/` | 匯出子資料夾 | 匯出的 GPX 檔, 圖片與影片 | `ExportCoordinator`, `VideoService` |
| `{jiudge}/photos/` | - | 先前版本使用, 本版啟動時刪除 | 無. `ProcessStartup` 刪除它 |

名稱採英文小寫, 使以 USB 連接的電腦與各種檔案管理程式皆能正確顯示. `plans/` 與 `tracks/` 合稱路線子資料夾, 檔案的種類只由所在的子資料夾決定 (PES §6.1).

程式內以相對於 Jiudge 資料夾的路徑指稱路線檔案, 即 `plans/{檔名}` 或 `tracks/{檔名}` (未能搬移的檔案為 `paths/{檔名}`), 以下稱為**路線指稱**. 檔案清單, 摘要快取的鍵, 已開啟路線的清單, 規劃草稿的 `source` 與錄製暫存檔的 `source` 及 `commit.file` 皆使用它. 兩個子資料夾可以有相同的檔名, 兩者皆列出. 新檔寫入種類對應的子資料夾, 取代與改名留在原子資料夾.

先前版本保存的指稱只有檔名, 或為 `../plans/{檔名}` 與 `../tracks/{檔名}`, 讀取時換為路線指稱. 後兩者去除 `../`. 只有檔名者在兩個路線子資料夾中尋找, 規劃草稿的 `source` 先找 `plans/`, 其餘先找 `tracks/`, 皆沒有時再找 `paths/`; 找不到時依該處的 "檔案不存在" 處理.

先前版本的路線檔案可能位於 `{jiudge}/paths/`, 使用者也可能把舊備份的 `paths/` 複製回手機. `PathStore` 在每次存取之前依下列規則分配, 沒有檔案存取權時不進行, 之後再試:

- 依內容判定種類, 含 `seg` 者搬到 `plans/`, 不含 `seg` 而含 `pt` 者搬到 `tracks/`. 以改名搬移, 內容不變, 每個檔案獨立進行, 中斷後下次繼續. 改名後通知媒體掃描 ([§3.5](#sec-3-5)).
- 目標已有同名的檔案時, 位元組完全相同者刪除 `paths/` 中的那一份; 不同者以 `-2`, `-3` 等編號的檔名搬入, 兩者皆保留.
- 無法讀取, 或兩種紀錄皆沒有者留在 `paths/`, 計入無法讀取的檔案數.
- 讀取發生錯誤, 改名失敗, 或為接續錄製中的原檔者留在原處, 以 `paths/{檔名}` 指稱並依內容判定種類, 照常列出. 這樣的檔案被取代或改名時, 新的內容寫入它的種類的子資料夾.
- `paths/` 清空後刪除, 只刪除空的資料夾.

更早版本的 `plans/` 與 `tracks/` 子資料夾與本版的同名, 其中的檔案直接適用, 不搬移.

先前版本的 `{jiudge}/photos/` 存放照片複本, 每次錄製的照片一個資料夾. 本版不建立也不讀取它. `ProcessStartup` 發現它存在時, 依下列規則連同全部的內容刪除 (PES §6.1):

- 刪除的對象只有 `{jiudge}/photos/` 這個資料夾與其內容. 同名的一般檔案不刪除. 其中的符號連結只刪除連結本身, 不及於它所指的位置. 不讀取複本的內容, 不檢查相簿中是否有對應的照片, 也不修改任何路線檔案與錄製暫存檔.
- 刪除與其他轉換無關, 不需等待 `paths/` 的檔案分配. 它在 `ProcessStartup.run` 的其餘工作完成, 等待它的模組皆已放行之後, 於同一個背景執行緒進行, 使大量的檔案不延後啟動. 沒有其他模組讀寫這個資料夾, 因此不需與其他模組互斥.
- 沒有檔案存取權時不刪除. 主 Activity 進入 `onResume` 而權限已授予時, `LaunchCoordinator` 呼叫 `ProcessStartup.deletePhotoCopies` 補做, 在背景執行緒進行, 與錄製的狀態無關.
- 逐一刪除檔案與資料夾, 一個失敗時繼續刪除其餘, 最後刪除 `photos/` 本身. 有任何一項無法刪除時不告知使用者, 也不影響其他轉換與啟動, 留到下次行程啟動時再試. 途中行程被結束時亦同.
- 同一個行程中, 有存取權而嘗試過一次之後不再嘗試. 補做與啟動時的刪除以同一把鎖互斥.
- 刪除後依 [§3.5](#sec-3-5) 通知媒體掃描. 部分無法刪除時同樣通知.

使用者把含 `photos/` 的舊備份複製回手機時, 於下次行程啟動時同樣刪除.

畫面上顯示的位置, 寫法為使用者在檔案管理程式中看到的路徑 (PES §6.5, §10). Jiudge 資料夾為 `文件／Jiudge`, 匯出的檔案為 `文件／Jiudge／exports／{檔名}`. 這兩個字串是畫面文字, 以全形斜線分隔.

資料夾依下列規則處理:

- 資料夾在第一次寫入時由 `JiudgeDirs` 建立, 包括 `{jiudge}` 本身. 列出檔案時資料夾不存在, 視為沒有任何檔案, 不建立也不顯示錯誤.
- 沒有所有檔案存取權 (Android 10 以下為儲存權限) 時, 讀寫 Jiudge 資料夾的操作在開始前即由 `PermissionCoordinator` 擋下, 顯示未取得存取權的訊息 (PES §2.3). 權限在操作途中被撤銷而使讀寫失敗時, 依該操作的失敗處理, 錯誤代碼為 `NO_ACCESS` ([§4.6](#sec-4-6)).
- 資料夾無法建立 (例如同名的一般檔案已存在) 時, 該操作失敗, 錯誤代碼為 `DIR_CREATE_FAILED`.
- 寫入時儲存空間不足, 該操作失敗, 錯誤代碼為 `NO_SPACE`. 寫入一律經暫存名稱 ([§3.3](#sec-3-3)), 失敗時刪除暫存名稱的檔案, 目標維持原狀.

## <a id="sec-3-2"></a>3.2 Jiudge 資料夾中的檔名

路線檔案的檔名為 `{簡稱}-{createdAt}.jsonl`. {簡稱} 由名稱產生, 連續的非字母, 非數字, 非底線, 非連字號的字元換為一個底線, 再取前 40 個字元. {createdAt} 為檔頭的 `createdAt` ([§2.1.1](#sec-2-1-1)). 檔名只用於區分檔案, 名稱以檔頭的 `name` 為準, 因此名稱可以使用任何字元, 同名的兩個檔案也可以並存 (PES §6.1). 依下列規則產生與變更:

- 寫入新檔時, 產生的檔名已被同一個子資料夾中的另一個檔案使用, 即在副檔名之前加上 `-2`, 仍重複則依序改為 `-3`, `-4`, 直到不重複.
- 改名時檔名隨新名稱改變. `PathStore` 以新檔名寫成新的內容後, 刪除原檔. 兩步之間被中斷時, 新舊兩個檔案並存, 檔案管理畫面兩者皆列出, 內容不遺失. 原檔無法刪除時刪除新檔, 改名失敗.
- 編輯後存檔, 新內容取代原檔. 編輯後另存新檔, 依寫入新檔的規則寫成, `createdAt` 為儲存的時刻, 原檔不變. 接續錄製後儲存, 新內容以新名稱的檔名寫成, 取代原檔.
- 名稱未改變或只改變大小寫時 (改名與儲存皆同), 檔名不變, 以改名方式直接取代原檔 (AD-17).

匯出的檔案, 檔名為名稱加上副檔名 `.gpx`, `.png` 或 `.mp4` (PES §10). 名稱依下列規則轉換為檔名:

- 字元 `\ / : * ? " < > |` 與控制字元換為 `-`.
- 結尾的句點與空白去除, 因為部分電腦的檔案系統不接受它們. 去除後為空字串時, 以 `-` 代替.
- 開頭的句點換為 `-`, 因為以句點開頭的檔案會被隱藏.
- 檔名 (含副檔名) 以 UTF-8 編碼超過 241 位元組時, 自名稱的結尾逐字刪除至不超過為止, 使加長 14 位元組的暫存名稱 ([§3.3](#sec-3-3)) 仍在檔案系統的 255 位元組上限之內. 名稱最長 50 字, 這項截斷只在名稱含大量非 BMP 字元時發生.
- 同名的檔案已存在時詢問使用者 (PES 第 10 章). 自動編號的檔名為名稱之後加上半形空白與括號中的編號, 例如 `玉山 (2).gpx`. 編號自 2 起, 取第一個不存在者. 截斷時刪除名稱的結尾, 保留編號. 使用者重新輸入的名稱依上述規則轉換.

## <a id="sec-3-3"></a>3.3 暫存名稱與啟動時的清除

寫入 Jiudge 資料夾與專屬空間的檔案, 除了錄製暫存檔的逐行附加以外, 一律由 `SafeWrite` 先以**暫存名稱**寫入同一個資料夾, 寫完並同步後, 以 `File.renameTo` 改名為目標的檔名. 目標已存在時, 改名直接取代它, 改名之前不刪除目標 (AD-17). 改名失敗時刪除暫存名稱的檔案, 該次寫入失敗.

暫存名稱為 `.{目標檔名}.{8 個隨機的小寫十六進位字元}.tmp`, 例如 `.上山-1766112000000.jsonl.1a2b3c4d.tmp`. 判定規則為 "以句點開頭且以 `.tmp` 結尾". 以句點開頭的檔案一律不列入檔案管理畫面與匯入的清單 (AD-17), 也不通知媒體掃描 ([§3.5](#sec-3-5)).

行程啟動時, `ProcessStartup` 在任何單位開始工作之前, 依下列規則清除殘留的暫存. 沒有所有檔案存取權時, 跳過 Jiudge 資料夾的部分, 待下次行程啟動時再清除.

- 在 Jiudge 資料夾中, 刪除 `plans/`, `tracks/`, `paths/` 與 `exports/` 中符合暫存名稱判定規則的檔案. 另刪除先前版本留下的 `paths/*.jsonl.tmp` 與 `paths/*.migrating`. 但先前版本取代路線檔案時, 先刪除原檔才把 `.jsonl.tmp` 改名, 因此去除 `.tmp` 後的檔案不存在, 且 `.jsonl.tmp` 已寫完 (檔頭有效並以換行結尾) 時, 改為補做這次改名. 先前版本的錄製暫存檔 `paths/.recording-*.jsonl` 依 [§3.4](#sec-3-4) 的升級規則處理.
- 在專屬空間中, 刪除 `share/` 與 `video/` 的全部內容 (AD-17), 以及各資料夾中符合暫存名稱判定規則的檔案. 錄製暫存檔, 規劃草稿, 待匯入的 GPX 副本與下載中的地圖資料不刪除.
- 專屬空間的 `mapdata/` 依 [§3.4](#sec-3-4) 刪除不再使用的版本資料夾.

## <a id="sec-3-4"></a>3.4 專屬空間的配置

`{app}` 為 `Context.getExternalFilesDir(null)`, 取不到時改用 `Context.getFilesDir()` 之下的 `external`. 專屬空間由兩處組成, 即 `{app}` 與 Android 存放 SharedPreferences 的位置, 後者只存放設定項與待告知的結果 ([§2.7](#sec-2-7), [§2.11](#sec-2-11)). `{app}` 之下各資料的位置如[表 3-2](#tab-3-2), 皆由 `AppPaths` 提供.

> <a id="tab-3-2"></a><small>表 3-2. 專屬空間的配置</small>

| 位置 | 內容 | 讀寫的模組 |
|---|---|---|
| `{app}/mapdata/manifest.json` | 地圖資料清單 ([§2.4](#sec-2-4)) | `MapDataManifest` |
| `{app}/mapdata/manifest.pending.json` | 待套用的清單 ([§2.4](#sec-2-4)) | `MapDataManifest` |
| `{app}/mapdata/unreadable.json` | 無法讀取的紀錄 ([§2.5](#sec-2-5)) | `MapDataHealth` |
| `{app}/mapdata/{項目}-{n}/` | 一項地圖資料的一個版本, 稱為**版本資料夾**. {項目} 為 [§2.4](#sec-2-4) 的 `id`, {n} 為開始下載該版本的時刻 (epoch 毫秒). 下載中的 `.part` 與 `.part.meta` ([§2.10](#sec-2-10)) 也在其中 | `MapDataInstaller`, `Downloader` |
| `{app}/routing-profiles/` | 路線計算的兩個設定檔 (`hiking-mountain.brf`, `hiking-mountain-tough.brf`) 與使用中的 `lookups.dat` 的複本. 不屬於任何版本資料夾, 不隨地圖資料的版本刪除 | `ProcessStartup`, `RouteCalculator` |
| `{app}/places/places.index` | 地點索引 ([§2.6](#sec-2-6)) | `PlaceIndexStore` |
| `{app}/recording/journal.jsonl` | 錄製暫存檔 ([§2.2](#sec-2-2)); 無法解析時改名為 `journal.broken.jsonl` | `RecordingJournal` |
| `{app}/planning/draft.jsonl` | 規劃草稿 ([§2.3](#sec-2-3)) | `PlanEditor` |
| `{app}/state/opened.json` | 已開啟路線的清單 ([§2.8](#sec-2-8)) | `OpenedPaths` |
| `{app}/state/path_summaries.json` | 摘要快取 ([§2.9](#sec-2-9)) | `PathSummaryCache` |
| `{app}/import/pending.gpx`, `pending.json` | 待匯入的 GPX 副本 ([§2.12](#sec-2-12)) | `ImportCoordinator` |
| `{app}/share/` | 分享的 GPX 檔的暫存檔 (AD-18), 檔名同匯出的檔名 ([§3.2](#sec-3-2)) | `ExportCoordinator` |
| `{app}/video/` | 影片製作的快照與 MP4 暫存檔 (AD-15) | `VideoSnapshot`, `VideoEncoder` |

設定項與待告知的結果由 `AppSettings` 讀寫, 不列於表 3-2.

首次下載, 補下載與地圖更新皆把一個項目下載並解壓縮到一個新的版本資料夾. 一個版本資料夾被地圖資料清單或待套用的清單引用時為使用中; 尚未被任一份清單引用的版本資料夾, 即系統架構分析所稱的更新暫存區. 版本資料夾依下列規則保留與刪除:

- 一個項目下載, 解壓縮並驗證完成後, `MapDataInstaller` 在版本資料夾中寫入完成標記 `.complete.json`, 內容為 `{"v":1, "sources":[{"name":檔名, "lastModified":時刻, "size":位元組數}], "files":[{"path":相對路徑, "size":位元組數}]}`, 前者為下載的來源檔, 後者為安裝的檔案. `lastModified` 為版本時刻 ([§8.4](#sec-8-4)).
- 一個來源檔下載完成而項目尚未安裝完成時, 在版本資料夾中以 `.downloaded.json` 記錄它的 `name`, `lastModified` 與 `size`, 中斷後不必重新下載已完成的檔案. 寫入完成標記後刪除. 解壓縮時發現壓縮檔損毀, 即刪除整個版本資料夾.
- 新的版本資料夾的 {n} 取開始下載的時刻, 且必大於該項目既有的全部版本, 使手機的時刻被調回時, 新版仍排在舊版之後.
- 開始下載一個項目時, 若該項目已有未被引用, 且 {n} 大於使用中版本的版本資料夾, 依下列規則處理. 有完成標記, 且每個來源檔在網站上的版本時刻與大小皆與標記相同時, 不再下載, 直接以該資料夾寫入清單. 有完成標記而任一項不同時, 建立新的版本資料夾重新下載. 有完成標記而無法向網站查詢時, 該項目以網路的錯誤失敗. 沒有完成標記時沿用它續傳. 沒有這種資料夾時建立新的版本資料夾.
- 行程啟動時, `ProcessStartup` 對每個項目刪除兩種版本資料夾, 即未被兩份清單引用而 {n} 小於或等於使用中版本者 (已被取代的舊版), 以及未被引用者之中 {n} 不是最大者. 舊版因此在套用後的下次行程啟動時刪除, 這時已沒有模組讀取它 (AD-11). 未被引用而 {n} 最大者保留, 供續傳或等待套用. 這是 AD-17 "更新暫存區不在清除之列" 的做法, 即每個項目只保留最新的一份未被引用的版本資料夾作為更新暫存區, 與它並列的較舊的未被引用者是被新的下載取代的暫存, 一律刪除.
- 上述的使用中版本, 取兩份清單所引用的版本資料夾中最大的 {n}. 清單只引用先前版本的資料夾時, 未被引用者只保留 {n} 最大的一個. 清單的檔案存在但讀取失敗時, 該次不刪除任何版本資料夾.
- 套用之後到下次行程啟動之前, 舊版仍佔用空間. 這段空間已不計入可用空間, 因此 [§8.3](#sec-8-3) 的所需空間不另加計舊版.

先前版本的 Jiudge 把地圖資料放在 `{app}/map/` (底圖, 地圖樣式及其圖示資料夾, `hgt/` 中的高程資料, 地點索引 `places.index` 與版本紀錄 `mapdata_versions.tsv`), `{app}/brouter/segments4/` 與 `{app}/brouter/profiles2/` (路網資料與 `lookups.dat`), 下載的暫存放在 `{app}/.staging/`. 錄製暫存檔則放在 `{jiudge}/paths/.recording-{開始時刻}.jsonl`. 更新安裝本版之後的第一次行程啟動, `ProcessStartup` 依下列規則轉換:

- 依 [§2.4](#sec-2-4) 的規則, 以 `map` 與 `brouter` 兩個資料夾的現有位置寫成地圖資料清單, 檔案不搬移. 這兩個資料夾在不再被任何清單引用之後, 於行程啟動時刪除. 清單未能寫入 (例如空間不足) 而其中仍有完整的項目時保留, 下次行程啟動時再轉換. 圖示資料夾 `moiosmhs_res/` 不存在或沒有檔案時, 地圖樣式視為未安裝.
- 刪除 `{app}/brouter/profiles2/` 中的兩個設定檔 (改放 `{app}/routing-profiles/`), `{app}/map/places.index`, `{app}/map/peaks.index`, `{app}/.staging/` 與先前版本的圖磚快取 `{app}/../cache/rudymap/`. 地點索引於地圖繪出後在 `{app}/places/` 重建 ([§7.1](#sec-7-1)).
- `{app}/recording/journal.jsonl` 不存在, 而 `{jiudge}/paths/` 中有先前版本的錄製暫存檔時, 把修改時刻最新的一個複製為錄製暫存檔 (`startedAt` 取其檔頭的 `createdAt`), 之後依 [§2.2](#sec-2-2) 恢復為已暫停. 複製完成後刪除全部先前版本的錄製暫存檔, 複製的來源最後刪除. `journal.jsonl` 已存在, 而它的 `startedAt` 與 `name` 和其中一個舊檔的 `createdAt` 與 `name` 相同時, 表示上次在刪除之前被結束, 這時只補做刪除.
- 任一個先前版本的錄製暫存檔讀取失敗時, 不轉換也不刪除, 於下次再試. 全部的檔頭皆無效時同樣保留.
- 先前版本接續錄製的暫存檔沒有記錄原檔, 因此同樣恢復為一次新的錄製, 內容為原軌跡加上接續的部分. 原檔不受影響.
- 讀取 `{jiudge}/paths/` 需要所有檔案存取權. 行程啟動時沒有權限, 上一項轉換略過, 錄製的狀態維持未錄製 (專屬空間中沒有錄製暫存檔). 之後主 Activity 進入 `onResume` 而權限已授予, 且錄製的狀態仍為未錄製時, `LaunchCoordinator` 在背景執行上一項轉換, 轉換出錄製暫存檔即要求錄製服務恢復 ([§4.1.2](#sec-4-1-2)), 並顯示 "未儲存的錄製" 對話框. 錄製期間 (錄製中或已暫停) 取得權限時不轉換, 舊位置的檔案留到本次錄製結束後的下一次 `onResume`.

## <a id="sec-3-5"></a>3.5 媒體掃描

Android 的媒體資料庫不會自動登錄以一般檔案寫入的新檔, 以改名取代的檔案也會從資料庫消失. 媒體資料庫供相簿與其他 App 的檔案搜尋使用. 為使 Jiudge 寫入的檔案在這些地方與以 USB 連接電腦時立即可見 (PES §6.5), `MediaScan` 以 `MediaScannerConnection.scanFile` 依下列規則通知媒體掃描:

- 路線檔案與匯出的檔案寫入或改名完成後, 對正式的檔名通知. 以改名取代既有的檔案時同樣通知.
- 路線檔案改名或由 `paths/` 搬入路線子資料夾後, 對新的檔名通知. 刪除的單一檔案不通知, 媒體資料庫會自動移除它.
- 刪除先前版本的照片複本後 ([§3.1](#sec-3-1)), 對 `photos/` 與其下每個已刪除的子資料夾的路徑通知, 使複本自相簿與媒體資料庫的查詢結果消失.
- 暫存名稱的檔案不通知.

通知不等待掃描完成, 掃描失敗也不影響寫入的結果.

# <a id="sec-4"></a>4. 介面

本章列出全部的介面, 包括主 Activity 與三個服務之間的命令與共享狀態 ([§4.1](#sec-4-1)), 共用元件與基礎模組的介面 ([§4.2](#sec-4-2)), 對其他 App, 媒體資料庫與 Android 系統的介面 ([§4.3](#sec-4-3)), GPX 匯入與匯出的欄位對應 ([§4.4](#sec-4-4), [§4.5](#sec-4-5)), 內部錯誤與 PES 訊息的對應 ([§4.6](#sec-4-6)), 以及例外的彙整 ([§4.7](#sec-4-7)). 介面以 Kotlin 的宣告表達, 宣告中的註解說明參數與結果的意義.

各介面的錯誤以 [§4.6](#sec-4-6) 的錯誤代碼表示. 除非另有說明, 介面的呼叫皆在背景執行緒進行, 不在負責畫面的執行緒上讀寫檔案.

## <a id="sec-4-1"></a>4.1 主 Activity 與三個服務

主 Activity 以 intent 向服務傳送命令, 服務把結果與進度寫入行程內的共享狀態, 由主 Activity 訂閱 (AD-1). 命令的 intent 由各服務的 companion object 中的函數產生並送出, 呼叫者不自行組合 intent, 使 action 與 extra 的名稱只定義在服務之內. 未採用以 `bindService` 呼叫服務的函數, 因為綁定不能使服務在主 Activity 結束後繼續成為前景服務; 只有沒有位置權限而恢復錄製時以綁定維持服務, 見 [§7.3](#sec-7-3). 啟動服務的命令, 除了 `recover()` 以外, 以 `ContextCompat.startForegroundService` 送出; `recover()` 與服務已在執行時的命令以 `Context.startService` 送出. 命令的 action 字串一律以 `io.github.nexgus.jiudge.action.` 開頭.

共享狀態為各服務的 Kotlin `object`, 以 `StateFlow` 提供狀態. 命令的一次性結果 (例如儲存成功或失敗) 也以 `StateFlow` 保存, 直到主 Activity 處理後呼叫 `consume` 清除, 因此主 Activity 不在螢幕上時產生的結果, 於它下次進入 `onStart` 時處理; 只有最近一個結果被保存. 結果在畫面上的呈現方式見[第 6 章](#sec-6).

### <a id="sec-4-1-1"></a>4.1.1 下載服務

下載服務的命令如[表 4-1](#tab-4-1). 各命令由 `DownloadService` 的 companion object 提供, 第一個參數為 `context`, 表中省略. 命令只在主 Activity 位於前景時呼叫; 呼叫的同時進入背景而系統不允許啟動服務時, 該命令不執行, 狀態不變.

> <a id="tab-4-1"></a><small>表 4-1. 下載服務的命令</small>

| 命令 | 呼叫者 | 輸入與結果 | 錯誤與觸發條件 | 重複呼叫 |
| --- | --- | --- | --- | --- |
| `startInstall(items)` | `DownloadScreenState` | 輸入: 要下載的項目 (`basemap`, `theme`, `dem`, `routing` 的子集). 依序下載, 驗證並安裝各項, 每項完成即寫入地圖資料清單. 全部完成時 `DownloadStatus.install` 為 `Done` | `NET_UNREACHABLE`, `HTTP_ERROR`, `NET_INTERRUPTED`, `FILE_CORRUPT`, `NO_SPACE`; 任一項失敗即停止, 狀態為 `Failed(項目, 錯誤)`, 已完成的項目保留 | 已有工作進行時忽略 (AD-11) |
| `measure(items)` | `DownloadScreenState` | 輸入: 尚未安裝的項目. 向網站查詢各項的下載量, 並依[第 8 章](#sec-8) 取得解壓縮後的大小. `DownloadStatus.check` 依序為 `Checking`, `Checked(各項的大小)`, 下載畫面據以顯示下載總量與檢查所需空間 (PES §3.2) | 無法查詢任一項時為 `Failed(NET_UNREACHABLE)`, 下載畫面顯示失敗與 "重試" | 查詢中忽略 |
| `checkUpdate()` | 地圖更新對話框 | `DownloadStatus.check` 依序為 `Checking`, `Checked(各項的狀態與下載量)` | 個別項目無法查詢時該項為 `CheckFailed`; 全部無法查詢時為 `Failed(NET_UNREACHABLE)` | 檢查中忽略. 更新進行中或已有待套用的清單時不檢查, 狀態維持 (PES §3.3) |
| `startUpdate(items)` | 地圖更新對話框 | 輸入: 要更新的項目. 依序下載, 驗證各項; 全部完成時寫入待套用的清單, `DownloadStatus.update` 為 `ReadyToApply` | 同首次下載; 任一項失敗即整次失敗 (PES §3.3), 已下載的部分保留 | 已有工作進行時忽略 |
| `cancel()` | 下載畫面, 更新進度的 banner, 地圖更新對話框, 下載與更新的通知 | 目前的工作停止, `.part` 保留 ([§2.10](#sec-2-10)), 狀態回到 `Idle`, 服務結束 | 無 | 沒有工作時忽略 |

`DownloadStatus` 提供下列狀態:

```kotlin
object DownloadStatus {
    val install: StateFlow<JobState>          // 首次下載與補下載
    val update: StateFlow<JobState>           // 地圖更新的下載
    val check: StateFlow<CheckState>          // 地圖更新的檢查與下載量的查詢
    fun consumeInstall(handled: JobState); fun consumeUpdate(handled: JobState)   // 畫面處理結果後呼叫, 狀態仍為 handled 時回到 Idle
    fun consumeCheck()                        // 對話框關閉與下載畫面開啟時呼叫, 避免再次開啟時短暫顯示舊的結果
}
sealed interface JobState {
    data object Idle : JobState
    data class Running(val item: String, val phase: Phase, val percent: Int,  // phase 為 DOWNLOADING 或 INSTALLING
                       val index: Int, val total: Int) : JobState             // 第 index 項, 共 total 項
    data object Done : JobState                                               // 只用於 install
    data object ReadyToApply : JobState                                       // 只用於 update
    data class Failed(val item: String?, val error: ErrorCode, val httpCode: Int?) : JobState
}
sealed interface CheckState {
    data object Idle : CheckState
    data object Checking : CheckState
    data class Checked(val items: List<ItemCheck>) : CheckState
    data class Failed(val error: ErrorCode) : CheckState
}
data class ItemCheck(val item: String, val status: ItemStatus,   // UP_TO_DATE, NEWER, UNKNOWN, CHECK_FAILED (PES 表 3-2)
                     val remoteDate: Long?, val downloadBytes: Long, val unpackedBytes: Long)
```

`percent` 每變動 1 以上, 或項目, 階段改變時才更新. 行程重新執行後狀態為 `Idle`, 待套用的清單由 `MapDataManifest` 提供 ([§4.2.1](#sec-4-2-1)), 因此 "下載完成" 的 banner 在下次啟動時由清單判定, 不由本狀態判定.

### <a id="sec-4-1-2"></a>4.1.2 錄製服務

錄製服務的命令如[表 4-2](#tab-4-2).

> <a id="tab-4-2"></a><small>表 4-2. 錄製服務的命令</small>

| 命令 | 呼叫者 | 輸入與結果 | 錯誤與觸發條件 | 重複呼叫 |
| --- | --- | --- | --- | --- |
| `startNew()` | `RecordingControl` (權限已依 PES §9.2 取得之後) | 建立錄製暫存檔, 狀態為錄製中, 開啟定位 | 錄製暫存檔無法建立時不開始, 結果為 `StartFailed(錯誤)`. 無法成為前景服務時不開始, 結果為 `ResumeDenied` | 錄製期間忽略 |
| `startContinuation(file)` | `RecordingControl`, 由路線卡或檔案管理畫面要求時 | 輸入: 原檔的路線指稱, 位於錄製軌跡子資料夾. 鎖定原檔, 以原檔建立錄製暫存檔 ([§2.2](#sec-2-2)), 狀態為錄製中 | 原檔不存在或無法讀取時為 `NOT_FOUND` 或 `UNREADABLE`, 錄製暫存檔無法建立時為寫入的錯誤. 皆以結果 `StartFailed(錯誤)` 回報, 不開始, 原檔解除鎖定. 無法成為前景服務時同 `startNew()` | 錄製期間忽略 |
| `pause()` | `RecordingControl`, 由錄製面板要求時 | 附加 `end`, 狀態為已暫停, 不再要求定位 | 附加失敗時仍轉為已暫停, 該筆保留於記憶體 ([§2.2](#sec-2-2)) | 非錄製中時忽略 |
| `resume()` | `RecordingControl`, 由錄製面板或 "未儲存的錄製" 對話框要求時; 已暫停時通知上的 "繼續錄製" 鍵 | 呼叫前已依 PES §9.3 取得精確定位與背景定位. 服務尚未成為前景服務時, 先成為前景服務 ([§7.3](#sec-7-3)). 附加 `sec`, 記憶體中保留的內容先行寫入 ([§2.2](#sec-2-2)), 狀態為錄製中. 尚未告知的 `WriteFailed` 一併清除, 因為錄製已不再暫停 | 沒有精確定位, 或無法成為前景服務時維持已暫停, 結果為 `ResumeDenied`. 附加失敗時維持已暫停, 該筆 `sec` 不保留, 結果為 `WriteFailed(錯誤)` | 非已暫停時忽略 |
| `save(name)` | `RecordingControl`, 由 "結束錄製" 對話框要求時 | 輸入: 名稱. 先完成照片的最後一次查詢 ([§5.4.2](#sec-5-4-2)), 再依 [§2.2](#sec-2-2) 的順序寫成路線檔案並刪除錄製暫存檔, 原檔解除鎖定, 狀態為未錄製, 服務結束. 結果為 `Saved(路線指稱)` | 名稱重複時狀態不變, 結果為 `SaveFailed(DUPLICATE_NAME)`. 寫入失敗時狀態不變, 錄製暫存檔保留, 結果為 `SaveFailed(錯誤)` | 儲存進行中忽略; 未錄製時忽略 |
| `discard()` | `RecordingControl`, 由 "不儲存" 的確認對話框要求時 | 刪除錄製暫存檔, 原檔解除鎖定, 狀態為未錄製, 服務結束. 結果為 `Discarded(原檔)`, 接續錄製時帶原檔的路線指稱以放回地圖 | 刪除失敗時狀態仍為未錄製, 殘留的錄製暫存檔於下次啟動時被恢復 | 未錄製時忽略 |
| `recover()` | `LaunchCoordinator`, 主 Activity 建立時. 服務尚未成為前景服務而位置權限已授予時, 於主 Activity 進入 `onResume` 時再次呼叫 | 依 [§2.2](#sec-2-2) 檢查錄製暫存檔. 可恢復時, 狀態為已暫停, 重新鎖定原檔, `RecordingStatus.recovered` 為開始時刻與距離. 已授予位置權限時, 服務成為前景服務並發出已暫停的通知; 沒有時依 [§7.3](#sec-7-3) 處理 | 無法解析時依 [§2.2](#sec-2-2) 改名保留, 狀態為未錄製, 不發事件 | 服務尚未成為前景服務時, 只重試成為前景服務. 服務已是前景服務時, 只重新發出通知, 使按鍵符合目前的權限. 未錄製時每次皆重新檢查, 因為取得檔案存取權後才轉換的舊版錄製暫存檔須再次檢查 ([§3.4](#sec-3-4)) |
| `describePhoto(photo, text)` | `PhotoDescriptionEditor` | 輸入: 照片的識別 (檔名與拍攝時刻) 與描述, 清空時為 `null`. 依 [§2.2](#sec-2-2) 附加紀錄, `RecordingStatus.photos` 的描述隨之改變. 結果寫入 `RecordingStatus.photoEdit` | 附加失敗時為寫入的錯誤. 照片來自原檔時為 `LOCKED`. 清單中沒有該張照片時為 `NOT_FOUND`. 皆維持原狀 | 內容相同時再附加一筆, 結果相同. 未錄製時忽略 |
| `removePhoto(photo)` | `PhotoViewerState` | 輸入: 照片的識別. 依 [§2.2](#sec-2-2) 附加 `unphoto`, `RecordingStatus.photos` 移除該張照片. 結果寫入 `RecordingStatus.photoEdit` | 附加失敗時為寫入的錯誤. 照片來自原檔時為 `LOCKED`. 皆維持原狀 | 清單中沒有該張照片時視為成功. 未錄製時忽略 |
| `checkPhotos()` | `LaunchCoordinator`, 主 Activity 進入 `onStart` 而狀態不是未錄製時 | 查詢一次尚未處理的照片, 依 [§5.4.2](#sec-5-4-2) 加入 | 相簿無法查詢時不加入, 下次查詢時再處理 | 查詢進行中時, 結束後再查詢一次. 未錄製時忽略 |

`RecordingStatus` 提供下列狀態與事件:

```kotlin
object RecordingStatus {
    val state: StateFlow<RecState>                 // IDLE 未錄製, RECORDING 錄製中, PAUSED 已暫停
    val recoveryChecked: StateFlow<Boolean>        // 本行程是否已完成第一次 recover() 的檢查; 為 true 時 state 與 recovered 已反映結果
    val foreground: StateFlow<Boolean>             // 錄製服務是否為前景服務 (§7.3); 未錄製時為 false
    val name: StateFlow<String>                    // "結束錄製" 對話框預填的名稱 (§5.13); 未錄製時為空字串
    val sourceFile: StateFlow<String?>             // 接續錄製的原檔的路線指稱, 檔案管理畫面據以註明 "錄製中"
    val parts: StateFlow<List<List<TrackPoint>>>   // 本次錄製的各錄製區段 (接續錄製時含原檔)
    val ends: StateFlow<List<Long?>>               // 各錄製區段結束的時刻, 與 parts 平行; 進行中, 或恢復前未記錄結束者為 null
    val sourcePoints: StateFlow<Int>               // 其中屬於原檔的點數
    val provisional: StateFlow<LatLong?>           // 寫入第一點之前的暫定起點 (PES §9.4)
    val isLocating: StateFlow<Boolean>             // 本區段尚未收到精度足夠的定位, 也沒有寫入點 (§5.1)
    val accuracyM: StateFlow<Float?>               // isLocating 期間顯示的目前精度
    val info: StateFlow<RecInfo>                   // 距離, 經過時間與累計爬升, 型別見 §4.2.11
    val photos: StateFlow<List<RecordedPhoto>>     // 照片的紀錄, 描述與位置, 以及是否來自原檔 (接續錄製時); 型別見 §4.2.12
    val photoEdit: StateFlow<PhotoEdit?>           // describePhoto 或 removePhoto 的結果, 尚未處理時不為 null
    val alerts: StateFlow<Set<RecAlert>>           // 目前的異常, 型別見 §4.2.11
    val recovered: StateFlow<RecoveryInfo?>        // 恢復為已暫停時的開始時刻與距離; "未儲存的錄製" 對話框處理後清除
    val isJournalBroken: StateFlow<Boolean>        // 錄製暫存檔無法讀取 (§2.2) 而尚未告知
    val outcome: StateFlow<RecOutcome?>            // 尚未處理的結果, 只保存最近一個; 型別見 §4.2.11
    fun consume(outcome: RecOutcome); fun consumeRecovered(); fun consumeJournalBroken(); fun consumePhotoEdit()
}
```

命令依送達的順序處理, 並依下列規則:

- "儲存" 等待照片處理完成的期間, 定位與其他命令照常處理. "結束錄製" 對話框在這段期間不能取消, 可以按 "不儲存". 期間收到 `save` 時忽略, 收到 `discard` 時取消儲存而改為不儲存, 因為它是使用者較晚的決定.
- 服務不在執行中而收到需要錄製的命令時, 命令沒有作用, 服務隨即結束.
- 非預期的例外只中止該命令, 記錄於系統的紀錄, 錄製繼續進行. 開始與儲存因此中止時, 結果為 `StartFailed(IO_ERROR)` 與 `SaveFailed(IO_ERROR)`. `describePhoto` 與 `removePhoto` 因此中止, 或因主 Activity 同時進入背景而無法送出時, `photoEdit` 的錯誤為 `IO_ERROR`, 因為畫面等待它的結果.

開始與恢復錄製時, 其他內容先寫入 `RecordingStatus`, `state` 最後才改變, 使畫面看到錄製中或已暫停時, 其餘的內容已備妥.

`ResumeDenied` 以[表 6-3](#tab-6-3) 權限 "開始或繼續錄製時未取得精確定位" 的限時訊息告知.

### <a id="sec-4-1-3"></a>4.1.3 影片製作服務

影片製作服務的命令如[表 4-3](#tab-4-3).

> <a id="tab-4-3"></a><small>表 4-3. 影片製作服務的命令</small>

| 命令 | 呼叫者 | 輸入與結果 | 錯誤與觸發條件 | 重複呼叫 |
| --- | --- | --- | --- | --- |
| `start(file, target, lengthSec, photos)` | `ExportCoordinator` | 先寫入製作中的紀錄 ([§2.11](#sec-2-11)). 輸入: 錄製軌跡的路線指稱, 匯出的檔名 (由 `ExportCoordinator` 依 [§3.2](#sec-3-2) 決定), 影片長度的秒數 ([§5.12.1](#sec-5-12-1)), 以及選取的照片的識別 (可以為空). 描述由服務自路線檔案讀取. 秒數超出範圍時, 以範圍內最接近的值製作. 建立快照時照片已不在手機上, 或 `PhotoReader.isReadable` 判定為無法讀取者, 影片略過該張照片. 複製單張照片時讀取失敗者同樣略過. 相簿無法查詢時製作失敗, 不視為照片皆已不在手機上. 製作途中解碼快照中的照片失敗 (例如記憶體不足) 時, 製作失敗. 快照已確認照片可以讀取, 之後的失敗不略過, 使影片不會缺少選取的照片而使用者不知情. 依 AD-15 製作, 完成後以匯出的檔名寫入 `{jiudge}/exports/`, `VideoStatus.state` 為 `Done(匯出的檔名)`, 發出製作完成的通知 | `NOT_FOUND`, `UNREADABLE`, `MAP_UNREADABLE` (地形圖貼圖無法繪製), `NO_SPACE`, `OUT_OF_MEMORY`, `SOURCE_UNREADABLE` (相簿無法查詢, 或快照中的照片無法解碼), `ENCODER_FAILED` 或寫入的錯誤, 皆使狀態為 `Failed(錯誤)`, 刪除暫存, 發出製作失敗的通知 | 製作中忽略; 畫面上 "製作影片" 已停用 (PES §10.4) |
| `cancel()` | 製作進度的 banner | 停止製作, 刪除暫存, 狀態為 `Idle`, 服務結束, 不發通知 | 無 | 沒有製作時忽略 |

```kotlin
object VideoStatus {
    val state: StateFlow<VideoState>   // Idle, Running(路線指稱, percent), Done(匯出的檔名), Failed(錯誤)
}
```

`percent` 涵蓋製作的全部步驟, 包括繪製貼圖與決定視角, 依各步驟預估所需的時間分配. 逐格繪製開始之前的步驟需時較久, 進度在這段期間同樣增加.

高程資料無法讀取時不是錯誤, 影片依 PES §10.4 以平面的地形製作. `PlaceIndex.places()` 為 `null` 時同樣不是錯誤, 影片不標示山頭.

## <a id="sec-4-2"></a>4.2 共用元件與基礎模組的介面

### <a id="sec-4-2-1"></a>4.2.1 地圖資料清單與無法讀取的紀錄

```kotlin
object MapDataManifest {
    val generation: StateFlow<Int>                 // 套用或寫入清單時加 1; 讀取地圖資料的模組據以重新開啟
    fun current(): Manifest?                       // 地圖資料清單; 不存在時為 null
    fun pending(): Manifest?                       // 待套用的清單; 不存在時為 null
    fun commitItem(item: ManifestItem)             // 下載服務: 首次下載與補下載的一項完成
    fun writePending(items: List<ManifestItem>)    // 下載服務: 地圖更新全部完成
    fun applyPending(): Boolean                    // 主 Activity: 以改名取代清單; 沒有待套用的清單時為 false
    fun missingItems(health: MapDataHealth): List<String>  // 不齊全或被記錄為無法讀取的項目 (§2.4)
}
object MapDataHealth {
    fun markUnreadable(item: String)               // 記錄目前清單中該項的 dir; 重複記錄只保留一筆
    fun unreadableItems(): Set<String>             // 與目前清單的 dir 相符者
}
```

`commitItem`, `writePending` 與 `applyPending` 的寫入失敗以 `IO_ERROR` 或 `NO_SPACE` 拋出. `commitItem` 與 `writePending` 讀取現行清單失敗時同樣拋出, 不以不完整的內容取代它. 待套用的清單無法解析時, `applyPending` 為 `false`. 呼叫者為下載服務時, 該項目視為失敗; 呼叫者為主 Activity 的套用時, 清單維持舊版, 不顯示已套用的訊息, 待套用的清單保留至下次啟動. `markUnreadable` 的寫入失敗不拋出, 該次紀錄遺失, 由下次讀取失敗時再記錄.

讀取地圖資料的模組在 `generation` 改變時, 關閉已開啟的檔案並依新的清單重新開啟. 已開始的工作 (例如一段路線的計算, 錄製中的一次海拔查詢) 以舊檔完成, 舊檔在改名取代後仍可讀取 (AD-11).

### <a id="sec-4-2-2"></a>4.2.2 地圖繪製元件

```kotlin
class RudyMapView(context: Context) : MapView {
    var unreadableListener: UnreadableListener?; var cameraListener: CameraListener?; var tapListener: MapTapListener?
    var drawnListener: (() -> Unit)?              // 畫面內的地圖第一次全部繪出時, 在主執行緒呼叫一次
    var gesturesEnabled: Boolean                  // 為 false 時不能以手勢移動地圖, 仍通知單擊與長按
    val camera: MapCamera; val projection: MapProjection
    val isMoving: Boolean                         // 手勢, 滑行或動畫進行中
    val labels: LabelOverlay                      // labels.pinned 為使用者選擇的地點與其名稱佔用的範圍
    var overlays: List<MapOverlay>                // 疊在底圖上的內容, 先列者在下, 預設只有 labels; PathOverlayLayer 列於其中時取代 labels
    var markingsEnabled: Boolean                  // 是否準備標示層的圖磚; false 時不佔用快取
    fun jumpTo(camera: MapCamera)                 // 立即移到
    fun moveTo(at: LatLong, x: Double, y: Double, zoom: Double, rotation: Float)   // 以動畫使 at 位於 (x, y); at 以外皆可省略
    fun fitTo(points: List<LatLong>, area: Rectangle?, endRoom: Double)            // §5.14 的框住路線; null 為整個檢視
    fun rotateTo(rotation: Float, pivot: LatLong?)
    fun drawMarkings(canvas: Canvas, projection: MapProjection)   // 每次重繪至多呼叫一次; markingsEnabled 為 false 或圖磚尚未備妥時不畫
    fun destroyAll()                              // 使用完畢時呼叫一次
}
data class PinnedPlace(val at: LatLong, val reserved: Rectangle)   // reserved 為圖釘與名稱佔用的畫面範圍, 原點為 at, 不隨地圖旋轉
fun interface UnreadableListener { fun onUnreadable(item: String) }   // item 為 basemap 或 theme
interface CameraListener { fun onCameraChanged(camera: MapCamera, byUser: Boolean); fun onCameraIdle(byUser: Boolean) }
interface MapTapListener { fun onTap(x: Float, y: Float); fun onLongPress(x: Float, y: Float) }   // 單擊在放開手指時立即通知
fun interface MapOverlay { fun draw(canvas: Canvas, projection: MapProjection) }                  // 以畫面座標繪製
data class MapCamera(val center: LatLong, val zoom: Double, val rotation: Float)                  // rotation 為地圖順時針轉過的角度
class MapProjection {                             // 已計入旋轉與縮放的小數部分
    fun toScreen(at: LatLong): Point; fun toLatLong(x: Double, y: Double): LatLong
    val metersPerPixel: Double; val bounds: BoundingBox
}

object MapImageRenderer {
    // 不經畫面, 以淺色的地圖樣式把 bounds 以 zoom 繪製成圖片. 結果的大小為 bounds 在該縮放下的像素數, 四捨五入為整數.
    // tilePx 為圖磚的邊長 (像素), 線寬, 字級與圖示的大小與它等比例; null 時為 mapsforge 依手機的螢幕密度決定的邊長.
    // layer 為 BASE (不含地名與圖示), LABELS (地名與圖示, 背景透明)
    // 或 TEXTURE (不含地名, 等高線的數字, 圖示與地形陰影).
    fun render(bounds: BoundingBox, zoom: Int, tilePx: Int?, maxPixels: Long, layer: MapLayerKind): Result<Bitmap>
}
object MarkingTheme {
    // 由已安裝的地圖樣式取出標示層的樣式 ([第 5 章]).
    fun from(theme: File): Result<XmlRenderTheme>
}
object SymbolIdentifier {
    // 依點選處查詢底圖的地物 (PES §4.6). 結果依 [第 5 章] 的規則排序.
    fun query(at: LatLong, zoom: Int, radiusPx: Float): Result<List<SymbolCandidate>>
}
data class SymbolCandidate(val symbol: String?,    // 中文名稱; 沒有對照時為 null
                           val name: String?, val ref: String?,   // name 與 ref 標籤的值
                           val surface: String?,   // 路面種類的中文名稱; 沒有資料或沒有對照時為 null
                           val icon: File?,        // 地圖樣式中的圖示; 線條與色塊為 null
                           val distanceM: Double, val at: LatLong)   // 與點選處的距離, 以及地物上距點選處最近的位置
object SymbolIcon { fun render(svg: File, sizePx: Int): Bitmap? }   // 縮放為邊長 sizePx 的正方形, 不論圖檔是否宣告 viewBox; 無法讀取時為 null
```

- 底圖或地圖樣式無法開啟或讀取時, `RudyMapView` 呼叫 `onUnreadable` 一次, 並經 `MapDataHealth` 記錄. `MapScreenState` 收到後顯示 "無法讀取地圖" 的對話框 ([表 6-3](#tab-6-3)), 繪製地圖時的失敗每個行程只顯示一次. 已繪出的部分維持 (PES §3.1). 改用新版而新版無法開啟時, 繼續顯示舊版. 清單再次寫入之前不重試.
- 其他模組以 `overlays` 疊上內容, 不使用 mapsforge 的圖層, 後者的內容隨圖磚放大, 旋轉時不保持正立. 地圖的手勢由 `RudyMapView` 處理 ([§5.14](#sec-5-14)), mapsforge 內建的手勢與點選通知皆不使用.
- `SymbolIdentifier` 在行程中第一次建立 `RudyMapView` 時取得讀取 `symbols.json` 所需的 context, 在此之後才能查詢.
- `MapImageRenderer.render` 在底圖或地圖樣式無法讀取時回傳 `MAP_UNREADABLE` 並記錄; 繪製的像素數超過 `maxPixels` 時不繪製, 回傳 `TOO_LARGE`; 記憶體不足時回傳 `OUT_OF_MEMORY`. 呼叫者收到後兩者時, 縮放減 1 再呼叫, 最多重試 3 次, 仍失敗即以 `OUT_OF_MEMORY` 失敗. 每減 1 級, 像素數約為四分之一, 3 次涵蓋 64 倍的差距.
- `maxPixels` 存成圖片時為 8,388,608 (約 2,900 x 2,900, ARGB 32 MB), 影片的貼圖時為 16,777,216, 邊長的上限依 [§5.12.3](#sec-5-12-3). 前者遠大於圖片中的地圖所需的像素數, 又不致使記憶體不足; 後者為 OpenGL ES 單一貼圖的上限.
- `SymbolIdentifier.query` 沒有地物時回傳空清單, 畫面顯示 "這裡沒有可查詢的符號" ([表 6-3](#tab-6-3)). 底圖無法讀取時回傳 `MAP_UNREADABLE`, 同樣顯示 "無法讀取地圖" 的對話框. 查詢由使用者發起, 因此每次失敗皆告知.
- 存成圖片時, `PathImage` 依序疊合 `BASE`, 路線, `LABELS` 與標記, 每繪製一層即疊入結果並釋放, 記憶體中同時至多有兩張圖. 影片的貼圖使用 `TEXTURE`, 縮放與圖磚的邊長依 [§5.12.3](#sec-5-12-3).
- 四者皆可重複呼叫, 結果只取決於輸入與目前的清單.

### <a id="sec-4-2-3"></a>4.2.3 路線疊圖元件

```kotlin
class PathPainter(density: Float, textSizePx: Float) {      // 只在單一執行緒上使用
    // 依 UX 規格書第 5 章與 §5.9 的畫法, 把 scene 中的路線畫到 canvas.
    // drawMarkings 把標示層畫到同一個 canvas, 由 draw 在路線的範圍內呼叫, 每次 draw 至多一次, trailsOnTop 為 false 時不呼叫;
    // drawLabels 畫地名與圖示.
    fun draw(canvas: Canvas, projection: MapProjection, scene: PathScene, options: PaintOptions,
             drawMarkings: (Canvas) -> Unit, drawLabels: (Canvas) -> Unit)
}
class PathScene {                                           // 路線在某一縮放下的幾何
    companion object {
        // 不可在主執行緒呼叫. slopes 為 null 時不含坡度分段.
        fun of(paths: List<PaintedPath>, projection: MapProjection, density: Float, slopes: SlopeSource? = null): PathScene
    }
}
fun interface SlopeSource { fun profile(part: List<LatLong>, previous: SlopeProfile?): SlopeProfile }

enum class PathStyleKind { RECORDING, TRACK, PLAN, EDITING, MEASURE }
data class PaintedPath(val kind: PathStyleKind,
                       val parts: List<List<LatLong>>,      // 各不相連的部分; 只有一點的路線, 其部分含該點
                       val points: List<PathPoint>,         // 只用於規劃路線與量測, 含起點與終點
                       val photos: List<PhotoGroup>,
                       val isSelected: Boolean,             // 選擇中的路線, 至多一條為 true
                       val topPass: Int)                    // 最上層為第幾次經過, 自 1 起算; 0 為後經過者在上
data class PathPoint(val at: LatLong,
                     val isImported: Boolean)               // 不能移除的路段兩端的點
data class PhotoGroup(val photos: List<PhotoMark>,          // 一個照片標記代表的照片, 依拍攝時刻排列, 至少一張
                      val thumbnail: Bitmap?)              // 第一張的縮圖; null 為尚未讀取或無法讀取
data class ProvisionalLink(val from: LatLong, val to: LatLong)   // 暫定的連線
data class PaintOptions(val slope: Boolean, val trailsOnTop: Boolean, val distanceMarkers: Boolean, val photoMarkers: Boolean,
                        val provisional: ProvisionalLink?)

class PathOverlayLayer(view: RudyMapView) : MapOverlay {    // 只在主執行緒呼叫
    var options: PaintOptions
    fun setPaths(paths: List<PaintedPath>)
    fun pathsAt(x: Float, y: Float, toleranceDp: Double): List<PaintedPath>   // 畫面上該處的路線, 上層者在前
}

fun countPasses(parts: List<List<LatLong>>): Int            // 重複經過的最大次數 (§5.9); 1 為沒有重複經過

fun groupPhotos(photos: List<PhotoMark>, projection: MapProjection, density: Float): List<List<PhotoMark>>   // §5.4.4
```

`PathPainter.draw` 沒有錯誤. `slope` 為坡度開關開啟且高程資料可以讀取; 高程資料無法讀取時為 `false`, 路線以種類的顏色畫出 (PES §7). `trailsOnTop` 為步道在上開關的狀態, 只決定是否疊上標示層, 與 `slope` 無關. `MapScreenState` 在路線或地圖資料改變時, 於路線經過的每一個 1 度方格 (一個高程資料檔) 查詢一點, 全部無法讀取才視為無法讀取. `PathOverlayLayer` 列於 `RudyMapView.overlays` 並取代 `labels`, 地名與圖示由它在路線之上畫出; 它依路線的有無與 `trailsOnTop` 自行設定 `markingsEnabled`. `setPaths` 以新的清單取代舊的, 重複呼叫相同的清單時不重繪. `PathScene` 在背景執行緒建立; 坡度開關開啟時, 新增的路線先以種類的顏色顯示, 坡度計算完成後改為坡度色; 已顯示的路線改變時, 維持原來的內容至計算完成; 同時有新增的路線時, 改變的路線亦先以種類的顏色顯示. 高程資料更換後重新計算坡度.

`isSelected` 由 `MapScreenState` 依目前顯示的路線卡設定, 不另外記錄選擇的狀態, 路線卡收起或被取代時即為 `false` (PES §11.4). 清單只有 `isSelected` 或 `topPass` 改變時, `PathOverlayLayer` 沿用已建立的幾何重繪, 方向箭頭在背景重新排列完成後更新. `PathPainter` 把選擇中的路線畫在全部的路線之上. 存成圖片時的繪製選項固定, 不讀取設定項 (PES §10.3). `slope` 與里程標記一律為 `true`, 只有高程資料無法讀取時 `slope` 為 `false`; `trailsOnTop` 與 `isSelected` 一律為 `false`, `topPass` 一律為 1.

`photoMarkers` 為 `false` 時不畫照片標記, 其值取自 `show_photo_markers` ([§2.7](#sec-2-7)). 存成圖片時一律為 `false`, 因為圖片不含照片標記 (PES §10.3). `photos` 由 `MapScreenState` 依 [§5.4.4](#sec-5-4-4) 的規則把照片合為標記後提供, `photoMarkers` 為 `false`, 或地圖畫面不在地圖狀態時為空清單. `thumbnail` 為 `null` 時, 標記的內部為白色, 讀取完成後重繪.

`topPass` 由 `OpenedPaths` 為每條已開啟的路線保存於記憶體, 預設為 1. `MapScreenState` 收到 "切換去回程" 時呼叫 `OpenedPaths.nextPass`, 加 1 並在超過最大次數時回到 1. 路線移出地圖後捨棄, 不寫入[已開啟路線的清單](#sec-2-8). 錄製中的錄製軌跡, 編輯中的規劃路線與量測的路線為 0. `topPass` 大於目前縮放下的最大次數時, 以實際的最大次數繪製.

### <a id="sec-4-2-4"></a>4.2.4 路線計算元件

```kotlin
class RouteCalculator {
    // 把 p 移到路網上最接近之處. maxSnapM 為 48 dp 在目前縮放下的地面距離 (§5.3). 成功時 points 只有移入後的一點.
    suspend fun snap(p: LatLong, maxSnapM: Double): RouteResult
    // 計算 from 到 to 的一段路線, 只經過與加在艱難路線上的端點相連的那一段艱難路線 (§5.3). newPointMaxSnapM 為 null 時兩端皆為已在路網上的點;
    // 不為 null 時端點為須移入路網的新點, 任一端移動超過它即為 NO_ROAD_NEARBY. 成功時 points 至少 2 點.
    suspend fun route(from: LatLong, to: LatLong, newPointMaxSnapM: Double?): RouteResult
}
sealed interface RouteResult {
    data class Success(val points: List<LatLong>, val snappedTo: LatLong) : RouteResult   // snappedTo 為 points 的最後一點
    data class Failed(val error: ErrorCode) : RouteResult
}
```

- `snap` 與 `route` 在呼叫者的協程中執行, 計算本身在 `Dispatchers.Default` 進行, 開始前等待 `ProcessStartup` 完成. 協程被取消時, 呼叫 BRouter 計算引擎的 `terminate()`, 計算在 2 ms 內結束. 取消以引擎的 `isTerminated()` 判定, 不以錯誤訊息判定, 並以 `CancellationException` 結束.
- 新點移入路網的距離超過上限時為 `NO_ROAD_NEARBY`; 兩點之間沒有相連的路網時為 `ROUTE_NOT_FOUND`; 不經過艱難路線即無法到達時為 `ROUTE_TOUGH_ONLY`; 一段路線的計算超過 60 秒時為 `ROUTE_TIMEOUT`; 路網資料無法開啟或讀取時為 `ROUTING_UNREADABLE`, 並經 `MapDataHealth` 記錄 `routing`. 判定的方式見 [§5.3](#sec-5-3), 對應的訊息見 [§4.6](#sec-4-6).
- 同一個 `RouteCalculator` 同時只執行一段計算. 前一段尚未結束時再次呼叫, 前一段先被取消.
- 艱難路線的規則 (PES §5.1) 由 `route` 處理, 呼叫者不另行指定.

### <a id="sec-4-2-5"></a>4.2.5 高程與統計計算元件

```kotlin
class DemElevation {
    fun elevationAt(lat: Double, lon: Double): Elevation
}
sealed interface Elevation {
    data class Value(val meters: Float) : Elevation
    data object OutOfCoverage : Elevation          // 涵蓋範圍外, 不參與爬升的比較 (PES §8.1)
    data object Unreadable : Elevation             // 高程資料無法讀取
}
object TraceStatsCalculator {
    // 各部分的時間 (§5.2), 自第一個帶 t 的點至該部分結束的時刻; 沒有帶 t 的點的部分不列入. compute 的總時間亦由它計算.
    fun recordedPeriods(times: List<List<Long?>>, sectionEnds: List<Long?>): List<LongRange>
    // 不可在主執行緒呼叫. parts 為各不相連的部分; times 與 parts 逐點對應, 沒有時間的點為 null; sectionEnds 與 parts 平行.
    // 不顯示時間與速度時 times 與 sectionEnds 為 null (§5.2).
    fun compute(parts: List<List<LatLong>>, times: List<List<Long?>>?, sectionEnds: List<Long?>?,
                dem: DemElevation): TraceStats
}
class RunningTotals(dem: DemElevation) {          // 錄製中逐點續算距離與累計爬升 (§5.2)
    val distanceM: Double; val ascentM: Double?
    fun startPart()                               // 開始一個不相連的部分
    fun add(p: LatLong)
}
object ElevationGrid {
    fun build(bounds: BoundingBox, spacingM: Double, dem: DemElevation): Result<FloatArray>
}
```

- 計算中發生例外 (例如路線的點含無效的座標) 時, `compute` 拋出 `STATS_FAILED`, 統計畫面以 "無法計算統計資料" 的對話框告知 ([表 6-3](#tab-6-3)).
- `TraceStats` 中依海拔計算的項目 (累計爬升與下降, 上坡與下坡里程, 最高與最低海拔, 高低差, 剖面圖的海拔) 在每一個取樣點的高程皆為 `Unreadable` 時為 `null`, 畫面顯示 "--" (PES §8.1).
- `ElevationGrid.build` 在高程資料無法讀取時回傳 `DEM_UNREADABLE`, 影片製作服務改以平面的地形製作 (PES §10.4).
- `DemElevation`, `TraceStatsCalculator` 與 `ElevationGrid` 的呼叫結果只取決於輸入與目前的地圖資料. `RunningTotals` 保有累計中的狀態, 沒有錯誤.

### <a id="sec-4-2-6"></a>4.2.6 地點索引元件

```kotlin
object PlaceIndex {
    val state: StateFlow<PlaceIndexState>          // Idle (尚未檢查, 或沒有底圖), Building(percent), Ready, Failed
    fun ensureUpToDate()                           // 進入地圖畫面後呼叫, 時機依 §7.1; 不符時在背景重建 (AD-12)
    fun places(): List<Place>?                     // Ready 時的全部地點; 其餘狀態為 null
}
object PlaceSearch {
    // 結果最多 50 筆, 另以 overflow 表示超過 50 筆. coverage 為底圖的範圍, 用於篩選座標的解讀.
    fun search(query: String, coverage: BoundingBox): SearchResult
}
object NearestSettlement {
    // at 鄰近的行政區名稱 (PES §4.5). 30 km 內沒有, 或底圖無法讀取時為 null.
    suspend fun find(at: LatLong): String?
}
object ProfilePlaces {
    // 依 PES §8.4 判定路線經過的地點. profile 為同一路線的剖面圖取樣;
    fun mark(parts: List<List<LatLong>>, profile: Profile, places: List<Place>,
             hidden: List<HiddenPlace>): List<ProfileMark>
}
```

- `ensureUpToDate` 在重建中再次呼叫時忽略. 重建失敗時 `state` 為 `Failed`, 畫面顯示 "地點搜尋準備失敗" 的 banner ([表 6-3](#tab-6-3)), 下次行程啟動時再試. 底圖更換時不待下次啟動, 立即重新檢查; 掃描中的底圖被取代時, 該次掃描取消並重新開始.
- `state` 為 `Idle` 時, 搜尋的處理與 `Building` 相同.
- 座標的結果以 `NearestSettlement` 取得鄰近的行政區, 不使用地點索引, 因為索引建立期間仍可輸入座標.
- `places()` 為 `null` 時, 地點搜尋只接受座標 (PES §4.5), 剖面圖不標示地點 (PES §8.4), 影片不標示山頭 (PES §10.4).

### <a id="sec-4-2-7"></a>4.2.7 路線檔案存取元件

```kotlin
class PathStore {                                             // 各函數不可在主執行緒呼叫
    fun list(): Listing                                       // 全部路線檔案的摘要, 以及無法讀取的檔案數. 以下的 file 皆為路線指稱 (§3.1)
    fun scan(cached: Map<String, Summary>): Map<String, Summary>   // 以路線指稱為鍵; 大小與修改時刻皆相符者沿用 cached (§2.9)
    fun load(file: String): SavedPath                         // 讀取一個路線檔案
    fun isNameAvailable(name: String, except: String?): Boolean
    fun saveNew(path: SavedPath, name: String): String        // 寫入 path.kind 對應的子資料夾, 回傳路線指稱
    fun replace(file: String, path: SavedPath, name: String): String   // 回傳新的路線指稱, 子資料夾不變
    fun rename(file: String, newName: String): String         // 回傳新的路線指稱, 子資料夾不變
    fun delete(file: String)                                  // 只刪除路線檔案, 不影響相簿中的照片
    fun addPhotos(file: String, photos: List<PhotoKey>): AddedPhotos   // 加入照片的紀錄; 重複者與已在檔案中者略過
    fun describePhoto(file: String, photo: PhotoKey, text: String?): String   // 寫入描述, null 為沒有描述; 回傳路線指稱
    fun removePhoto(file: String, photo: PhotoKey): String    // 從軌跡移除一張照片, 連同它的描述; 回傳路線指稱
    fun lock(file: String); fun unlock(file: String)          // 接續錄製中的原檔
    fun targetFor(path: SavedPath, name: String, source: String?): String    // 儲存時的正式路線指稱 (§3.2); 取代 source 時位於它的子資料夾, 新檔依 path.kind
    fun referenceOf(stored: String, preferred: PathKind): String   // 先前保存的指稱換為路線指稱 (§3.1); 只有檔名時先找 preferred 的子資料夾
    fun findRev(stored: String, rev: String): String?         // 檔頭的版次為 rev 的檔案, 以 stored 所指者優先; 沒有時為 null
    fun exists(file: String): Boolean
    fun createdAt(file: String): Long?                        // 檔頭的加入時間; 不存在或檔頭無效時為 null
    fun withdraw(file: String)                                // 刪除剛寫成的檔案, 供無法刪除原檔時恢復原狀
    fun writeTemp(path: SavedPath, name: String, target: String): TempFile   // 錄製服務儲存的第 1 步 (§2.2)
    fun publish(temp: TempFile): String                       // 錄製服務儲存的第 3 步
}
```

名稱依下列規則檢查, 儲存, 改名與匯入皆適用 (PES §6.1):

- 名稱先去除前後的空白 (Unicode 的空白字元). 去除後為空字串時, 呼叫者不得呼叫儲存的介面; 畫面上確認的按鍵已停用.
- 長度以字素叢集 (grapheme cluster) 計算, 即使用者看到的字數, 以 `BreakIterator.getCharacterInstance()` 計數, 上限 50. 輸入欄依同一個計數拒絕超過的字.
- 名稱重複的比對涵蓋兩個路線子資料夾, 不分種類, 也不分大小寫. 兩個名稱各自以 `uppercase(Locale.ROOT)` 再 `lowercase(Locale.ROOT)` 轉換後相同, 即為重複. `except` 為正在改名或取代的檔案, 不與自己比對.
- `saveNew`, `replace`, `rename`, `delete`, `addPhotos`, `describePhoto`, `removePhoto`, `writeTemp` 與 `publish` 以行程內同一把鎖序列化. 名稱的檢查與寫入在同一次持有鎖的期間完成, 使主 Activity 與錄製服務同時以相同的名稱儲存時, 只有先取得鎖者成功, 後者為 `DUPLICATE_NAME`. `list`, `scan` 與 `load` 不取得鎖.
- `replace`, `addPhotos`, `describePhoto` 與 `removePhoto` 的名稱與原檔的名稱相同 (不分大小寫) 時不檢查重複, 使同名的兩個檔案仍可改變地點與照片.
- 比對的對象為 `list()` 列出的全部路線檔案, 包括 [§3.1](#sec-3-1) 所述留在舊資料夾的檔案. 無法讀取的檔案沒有名稱, 不參與比對.

`addPhotos`, `describePhoto` 與 `removePhoto` 在持有鎖的期間重新讀取檔案, 只改變指定的照片的紀錄, 再依 `replace` 的方式寫入. 其他內容 (包括在相簿中找不到的照片的紀錄) 因此不變, 也不以較早讀取的內容覆蓋其他操作的結果. 要寫入的內容與檔案相同時不寫入. `addPhotos` 先以檔名與拍攝時刻去除 `photos` 中的重複, 再略過檔案中已有的紀錄, 張數以實際加入者計算.

三者回傳寫入後的路線指稱. 留在 `paths/` 的檔案被寫入時移到它的種類的子資料夾 ([§3.1](#sec-3-1)), 指稱因此改變. 呼叫者依下列規則更新:

- 指稱不變時, 呼叫者呼叫 `OpenedPaths.reload`. 路線沒有開啟時沒有作用.
- 指稱改變時, 呼叫者呼叫建構時取得的 `onRenamed`, 不自行通知其他模組. `MainActivity` 依序呼叫 `ScreenNavigator.renamed` (照片檢視畫面與統計畫面的項目), `FileManagerState.renamed` ("搜尋照片" 與 "製作影片" 對話框的對象), `StatsScreenState.renamed` 與 `OpenedPaths.renamed`. 畫面堆疊先於 `OpenedPaths` 更新.
- 照片檢視畫面檢視已開啟的路線時, 依 `OpenedPaths.paths` 與 `PhotoLookup.opened` 判定是否關閉. `OpenedPaths.paths` 沒有該指稱時, 路線已移出地圖 ([§2.8](#sec-2-8)), 關閉照片檢視畫面與其上的對話框, 回到地圖畫面. 有該指稱而 `PhotoLookup.opened` 沒有對應的鍵時, 照片尚未尋找完成, 維持原來的內容, 只去除使用者已移除的照片. 有鍵而清單為空時, 依 [§5.4.4](#sec-5-4-4) 關閉.
- 移除照片或儲存描述的進行期間不作上述判定, 兩者於 `onRenamed` 完成之後才結束, 使畫面堆疊已改用新的指稱而 `OpenedPaths` 尚未更新時不誤判為移出地圖.

接續錄製期間, 不能改變原檔的地點與照片, 因為錄製儲存時以錄製暫存檔的內容取代原檔, 期間寫入原檔的改變會遺失.

`PathStore` 的錯誤以 `JiudgeException` 拋出, 各介面的錯誤如[表 4-4](#tab-4-4).

> <a id="tab-4-4"></a><small>表 4-4. PathStore 的錯誤</small>

| 介面 | 錯誤與觸發條件 | 資料的狀態 | 重複呼叫 |
|:---|:---|:---|:---|
| `list`, `scan` | `NO_ACCESS`: 沒有檔案存取權. 個別檔案無法讀取不是錯誤, 計入無法讀取的檔案數 | 不變 | 每次重新掃描 (AD-5) |
| `load` | `NOT_FOUND`: 檔案不存在. `UNREADABLE`: [§2.1.3](#sec-2-1-3) 的情形. `NO_ACCESS` | 不變 | 每次重新讀取 |
| `saveNew`, `replace` | `DUPLICATE_NAME`. `NO_ACCESS`. `NO_SPACE`. `DIR_CREATE_FAILED`. `IO_ERROR`: 其他寫入的失敗, 以及檔名改變而原檔無法刪除 (此時刪除新檔) | 失敗時目標與原檔維持原狀 (AD-17) | 每次寫入新的內容與新的 `rev`; 以同一內容重複呼叫 `saveNew` 會產生第二個檔案, 呼叫者在第一次成功後即離開儲存的流程 |
| `replace` | 另有 `NOT_FOUND`: 原檔已不存在. 呼叫者改以 `saveNew` 寫成新檔 (PES §5.2) | 同上 | 同上 |
| `rename` | `DUPLICATE_NAME`. `LOCKED`: 接續錄製中的原檔. `NOT_FOUND`. `NO_ACCESS`. `NO_SPACE`. `IO_ERROR` | 失敗時原檔維持原狀 | 以相同的名稱重複呼叫時, 名稱與自己相同而不視為重複, 檔案以相同內容重寫 |
| `delete` | `LOCKED`. `NO_ACCESS`. `IO_ERROR`: 檔案無法刪除 | 失敗時維持原狀 | 檔案已不存在時視為成功 |
| `writeTemp`, `publish` | 同 `saveNew`; `DUPLICATE_NAME` 不與目標檔名及被接續的原檔比對 | 失敗時刪除暫存名稱的檔案, 原檔不變 | `publish` 成功後暫存名稱的檔案已不存在 |
| `addPhotos`, `describePhoto`, `removePhoto` | 同 `replace`, 但不檢查名稱. `LOCKED`: 接續錄製中的原檔. `describePhoto` 指定的照片不在檔案中時為 `NOT_FOUND` | 失敗時維持原狀 | 已加入的照片不重複加入, 相同的描述不重寫. `removePhoto` 的照片已不在檔案中時視為成功 |
| `lock`, `unlock` | 無. 鎖定只存在於行程的記憶體中, 行程重新執行後由錄製服務的恢復重新鎖定 | 不變 | 重複鎖定或解除沒有作用 |

### <a id="sec-4-2-8"></a>4.2.8 定位元件

```kotlin
object GpsSource {
    enum class Holder { MAP, RECORDING }
    fun request(holder: Holder)                   // 持有者要求開啟定位
    fun release(holder: Holder)                   // 持有者不再要求
    val fix: StateFlow<LocationFix?>              // 地圖顯示用的現在位置, 依 §5.1 的規則自兩種來源擇一
    val fixes: SharedFlow<LocationFix>            // 兩種來源的每一個定位, 不篩選也不合併, 依收到的順序; 供 FixGate 使用
    val fixStale: StateFlow<Boolean>              // 定位開啟中而最近一段時間沒有新的定位; 時間長度見第 5 章
    val gnss: StateFlow<GnssSummary?>             // 可見與使用中的衛星數, 平均訊號強度
    val serviceEnabled: StateFlow<Boolean>        // 手機的定位功能是否開啟
    val fineLocationGranted: StateFlow<Boolean>
    fun refreshPermissionState(context: Context)  // 權限改變後重新判斷, 必要時開始或取消訂閱
}
class HeadingProvider(context: Context) {
    val hasCompass: Boolean
    val heading: StateFlow<Float?>                // 手機朝向的方位角, 度; 沒有方向感測器時恆為 null
    val headingAccuracyDeg: StateFlow<Float?>     // 朝向的誤差, 度; 現在位置標記的方向扇形依它決定張角
    fun start(); fun stop()
}
```

`fixes` 的 replay 為 0, 緩衝 64 筆, 緩衝滿時捨棄最舊者. 錄製服務以它取得每一個定位交給 `FixGate`, 因為 `StateFlow` 會合併快速連續的值, 而點的寫入規則須看到每一個定位與其來源 ([表 5-1](#tab-5-1)). 未採用的做法是讓錄製服務另行訂閱 `LocationManager`, 這違反行程內只有一個定位元件 (AD-9). 兩個持有者可以同時提出要求 (AD-9). 任一持有者要求時即訂閱衛星與網路兩種定位, 兩者皆釋放時取消訂閱; 一方加入或離開時不中斷另一方的訂閱. 同一持有者重複 `request` 或 `release` 沒有作用. 沒有位置權限時不訂閱, `fineLocationGranted` 為 `false`, 取得權限後由 `refreshPermissionState` 重新判斷. `request` 不帶 context, 因此行程中第一次呼叫 `refreshPermissionState` 之前只登記持有者, 呼叫之後才訂閱. 它由 `MainActivity` 在 `onResume` 時呼叫, 錄製服務則在 `request(RECORDING)` 之前呼叫. 定位的頻率與最小距離見[第 5 章](#sec-5).

### <a id="sec-4-2-9"></a>4.2.9 剖面圖繪製元件與座標換算工具

```kotlin
object ProfileChartPainter {
    // 把剖面圖畫到 canvas. axis 為 DISTANCE 或 TIME; viewport 為顯示的範圍; cursor 為游標所在的取樣點, 圖片中為 null.
    fun draw(canvas: Canvas, size: Size, profile: Profile, marks: List<ProfileMark>, axis: Axis,
             viewport: Viewport, cursor: Int?, colors: ChartColors, scale: ChartScale)
}
object CoordinateFormat {
    // PES 表 4-5 的各種格式. 二度分帶的數字可能有數種解讀 (§5.7); 無法解析時為空的清單
    fun parse(text: String, coverage: BoundingBox): List<CoordinateReading>
    fun format(p: LatLong, format: CoordFormat): String?   // TWD67 在本島與澎湖以外時為 null (PES §4.4)
    fun copyText(p: LatLong, format: CoordFormat): String?   // 複製到剪貼簿的文字; 二度分帶為兩個整數 (PES §4.4)
}
data class GridCoordinate(val easting: Double, val northing: Double, val centralMeridianDeg: Int)
object Twd97 {
    fun centralMeridianOf(p: LatLong): Int         // 119 或 121, 畫面據以顯示分帶
    fun fromWgs84(p: LatLong): GridCoordinate
    fun toWgs84(grid: GridCoordinate): LatLong?    // 超出投影可換算的範圍時為 null
}
object Twd67 {
    fun isAvailable(p: LatLong): Boolean
    fun fromWgs84(p: LatLong): GridCoordinate?     // 不提供 TWD67 的地區為 null
    fun toWgs84(grid: GridCoordinate): LatLong?
}
object GeoMath {                                   // 距離單位為 m, 方位自正北順時針 0 至 360 度. cumulative 為 cumulativeDistances 的結果
    fun distance(a: LatLong, b: LatLong): Double   // WGS84 橢球上的 Vincenty 距離
    fun interpolate(a: LatLong, b: LatLong, fraction: Double): LatLong
    fun length(line: List<LatLong>): Double
    fun cumulativeDistances(line: List<LatLong>): DoubleArray
    fun pointAlong(line: List<LatLong>, cumulative: DoubleArray, distanceM: Double): LatLong
    fun nearestOnLine(line: List<LatLong>, p: LatLong, cumulative: DoubleArray, fromM: Double, toM: Double): LineProjection?
    fun rangesWithin(line: List<LatLong>, p: LatLong, radiusM: Double, cumulative: DoubleArray): List<ClosedFloatingPointRange<Double>>
}                                                  // rangesWithin 為折線與 p 相距 radiusM 以內的各段, 以沿線距離表示
data class LineProjection(val segment: Int, val fraction: Double, val point: LatLong, val distanceM: Double, val alongM: Double)
```

以上各項沒有錯誤, 也沒有狀態. `profile` 的海拔全部為 `null` 時, 統計畫面不呼叫 `draw`, 改顯示沒有高程資料的說明 ([表 6-3](#tab-6-3)).

### <a id="sec-4-2-10"></a>4.2.10 其他基礎模組

```kotlin
object SafeWrite {
    // 以暫存名稱寫入 target 所在的資料夾, 同步後改名取代 target (§3.3). 失敗時刪除暫存名稱的檔案並拋出.
    fun write(target: File, body: (OutputStream) -> Unit)
    fun isTempName(name: String): Boolean          // 以句點開頭且以 .tmp 結尾
}
object JiudgeDirs {
    fun root(): File; fun plans(): File; fun tracks(): File; fun exports(): File   // 皆不建立資料夾
    fun paths(): File                              // 先前版本的資料夾, 供搬移其中的檔案 (§3.1)
    fun legacyPhotos(): File                       // 先前版本的照片子資料夾, 只供刪除 (§3.1)
    fun ensure(dir: File)                          // 建立資料夾; 失敗時拋出 DIR_CREATE_FAILED
    fun hasAccess(context: Context): Boolean       // 是否有所有檔案存取權 (§9.1)
    fun displayPath(file: File?): String           // 畫面顯示的位置, 例如 文件／Jiudge／exports／{檔名}
}
object MediaScan { fun notify(path: File) }        // 不等待結果, 沒有錯誤
class AppSettings(context: Context) {             // [§2.7] 各鍵的 getter 與 setter; 值不在值域內時回傳預設值
    fun beginVideo(file: String)                   // §2.11; 寫入 video_active
    fun endVideo(result: VideoResult?)             // 寫入 video_result 並清空 video_active; 取消時為 null, 不改變 video_result
    val videoResult: VideoResult?                  // 尚未告知的結果; 沒有或無法解析時為 null
    fun clearVideoResult()                         // 告知後清空
}
object PathSummaryCache {
    fun load(): Map<String, Summary>               // 無法解析時為空的對照表
    fun save(entries: Map<String, Summary>)        // 失敗時不拋出, 下次掃描時重建
}
class ShareProvider : FileProvider() {             // §4.3.3 的內容提供者
    companion object {
        fun uriOf(context: Context, file: File): Uri   // file 須位於 {app}/share/
    }
}
object ProcessStartup {
    fun run(context: Context)                      // 由 JiudgeApp.onCreate 呼叫一次
    suspend fun await()                            // 等待 run 結束, 不論其結果; 各模組第一次讀寫前呼叫 (§7.1)
    suspend fun convertLegacyRecording(context: Context): Boolean   // §3.4 於 onResume 補做的轉換; 呼叫者先確認狀態為未錄製
    suspend fun deletePhotoCopies(context: Context)   // §3.1 於 onResume 補做的刪除; 沒有存取權, 資料夾不存在或本行程已嘗試過時沒有作用
}
```

`SafeWrite.write` 的錯誤為 `NO_ACCESS`, `NO_SPACE`, `DIR_CREATE_FAILED` 與 `IO_ERROR`, 依呼叫者的介面向上回報. 以同一個目標重複呼叫時, 每次皆以新的內容完整取代. `ProcessStartup.run` 與 `deletePhotoCopies` 的各項刪除失敗皆不拋出, 未刪除者於下次行程啟動時再刪除. `await` 不等待照片複本的刪除.

主 Activity 內各狀態持有者之間的呼叫規定於 [§6.8](#sec-6-8).

### <a id="sec-4-2-11"></a>4.2.11 單位內部與其他共用模組的介面

本節列出前述各節以外, 被其他模組呼叫的模組介面. 介面傳遞的資料型別如下, 經緯度為 WGS84 的度數, 時刻為 epoch 毫秒. 本節與 [§4.2.12](#sec-4-2-12) 的建構參數中, 有預設值而只供單元測試替換者 (例如背景工作的執行緒, 取得時刻的函數) 省略:

```kotlin
data class LocationFix(val lat: Double, val lon: Double, val timeMs: Long,
                       val fromGps: Boolean,                    // true 為衛星定位, false 為網路定位 (§5.1)
                       val accuracyM: Float?,                   // 水平精度, m; 以下各欄在定位沒有該值時為 null
                       val speedMps: Float?, val bearingDeg: Float?,   // bearingDeg 只在移動時有值 (§5.1)
                       val altitudeM: Double?, val verticalAccuracyM: Float?)
fun interface Progress { fun onProgress(done: Long, total: Long) }     // 位元組數; 網站沒有提供大小時 total 為 0
fun interface Verifier { fun verify(file: File) }                      // 不合格時拋出 FILE_CORRUPT (§8.2)
data class Completed(val lastModified: Long?, val size: Long)          // lastModified 為版本時刻 (§8.4); 網站沒有回應時為 null
data class InstallProgress(val phase: Phase, val done: Long, val total: Long)   // phase 見 §4.1.1; 位元組數
data class GpxContent(val name: String?, val parts: List<List<GpxPoint>>)       // name 依表 4-7 的順位, 皆沒有時為 null
data class GpxPoint(val lat: Double, val lon: Double, val timeMs: Long?)
data class SlopeProfile(val samples: List<SlopeSample>)                // 一個不相連的部分的取樣點 (§5.2)
data class SlopeSample(val distanceM: Double,                          // 沿該部分的距離
                       val elevationM: Float?, val slopeDeg: Float?)   // 上坡為正
data class Profile(val samples: List<ProfileSample>, val breaks: List<Int>,     // breaks 為第二個起各部分的第一個取樣點
                   val recorded: List<List<RecordedPoint>>)             // 各部分中有時間的點; 不顯示時間時為空
data class RecordedPoint(val distanceM: Double, val elapsedMs: Long)
data class ProfileSample(val distanceM: Double, val elapsedMs: Long?,  // 沿整條路線的距離與經過時間; 有時間範圍以外的取樣點時間為 null
                         val timeMs: Long?, val elevationM: Float?, val slopeDeg: Float?, val at: LatLong)
data class ProfileMark(val sample: Int, val place: Place)              // sample 為最接近的取樣點
enum class Axis { DISTANCE, TIME; fun fullViewport(stats: TraceStats): Viewport }   // fullViewport 為涵蓋整條路線的可見範圍
data class Viewport(val start: Double, val end: Double)                // 橫軸的可見範圍; 單位依 Axis 為 m 或 ms
data class ChartColors(val grid: Int, val label: Int, val cursor: Int, val halo: Int,   // 色值依 UX 第 6 章與表 3-1
                       val junction: Int)                              // junction 為不相連部分相接處的虛線; 一律傳入淺色值 (§5.10)
data class ChartScale(val density: Float, val textPx: Float)           // dp 的換算與文字大小
enum class SlopeClass { STEEP_UP, UP, GENTLE, DOWN, STEEP_DOWN }       // 表 5-2
data class TraceStats(val distanceM: Double, val ascentM: Double?, val descentM: Double?,   // 各項的定義見 PES 表 8-1
                      val uphillM: Double?, val downhillM: Double?, val maxElevationM: Float?, val minElevationM: Float?,
                      val profile: Profile, val time: TimeStats?)       // profile 供剖面圖使用; 不顯示時間與速度時 time 為 null
enum class TimeRecord { NONE, COMPLETE, PARTIAL, REVERSED }    // 時間的完整程度: 沒有, 每一點皆有, 只有部分的點有, 匯入的路線時間順序不正確
data class TimeStats(val startedAt: Long, val endedAt: Long, val totalMs: Long, val movingMs: Long,
                     val avgMps: Double?, val movingAvgMps: Double?, val maxMps: Double?)    // 除數為 0 時為 null

enum class PathKind { PLAN, TRACK }
data class SavedPath(val name: String, val kind: PathKind, val createdAt: Long, val origin: String,   // kind 取自所在的子資料夾, 其餘見表 2-1
                     val sections: List<TrackSection>, val photos: List<PathPhoto>,   // photos 為全部的紀錄, 不論能否在相簿中找到
                     val hidden: List<HiddenPlace>,
                     val unknown: List<String>)                                          // 未知種類的紀錄的原文 (§2.1.2)
data class PlanDraft(val source: String?, val path: SavedPath) {                         // §2.3; source 為原檔的指稱, 新規劃時為 null
    fun write(out: Writer)
    companion object { fun read(input: Reader): PlanDraft? }           // 無效的草稿為 null
}
data class OpenedPath(val id: Long, val file: String, val path: SavedPath, val parts: List<List<LatLong>>,   // id 在開啟期間不變, 改名後亦同
                      val distanceM: Double, val passCount: Int, val topPass: Int)
data class TrackSection(val points: List<TrackPoint>, val endedAt: Long?)                // endedAt 為 end 紀錄的時刻
data class TrackPoint(val lat: Double, val lon: Double, val timeMs: Long?, val network: Boolean,  // network 為 true 時寫入 src
                      val mark: WaypointMark?)                                           // pt 的 wpt
enum class WaypointMark { PLAN, FIXED }
data class Place(val name: String, val kind: String, val elevationM: Int?, val at: LatLong, val near: String?)   // §2.6 的一行
data class HiddenPlace(val name: String, val kind: String, val at: LatLong)
data class GnssSummary(val visible: Int, val used: Int, val averageCn0: Float?)          // 載波雜訊比, dB-Hz
sealed interface VideoResult {                                                           // §2.11 的 video_result
    data class Done(val file: String) : VideoResult
    data class Failed(val error: ErrorCode) : VideoResult
}
data class PathSummary(val file: String, val name: String, val kind: PathKind, val origin: String,
                       val createdAt: Long, val activityAt: Long, val distanceM: Double)  // §2.9
data class Summary(val size: Long, val mtime: Long, val path: PathSummary?)              // 摘要快取的一筆; 無法讀取的檔案 path 為 null
data class Listing(val paths: List<PathSummary>, val unreadable: Int) {
    companion object { fun of(entries: Map<String, Summary>): Listing }          // 由 PathStore.scan 的結果產生
}
data class TempFile(val temp: File, val target: String)                                  // target 為正式的路線指稱 (§2.2)
data class SearchResult(val places: List<Place>, val coordinates: List<CoordinateReading>,   // 輸入為座標時 coordinates 不為空
                        val overflow: Boolean)
data class CoordinateReading(val point: LatLong, val format: CoordFormat, val centralMeridianDeg: Int?)   // 輸入的一種解讀; WGS84 的中央經線為 null

data class RecInfo(val distanceM: Double, val finishedMs: Long,                          // finishedMs 為已結束的錄製區段的時間總和
                   val runningSince: Long?, val ascentM: Double?) {                      // runningSince 為目前區段第一點的時刻; 高程無法讀取時 ascentM 為 null
    fun elapsedMs(now: Long): Long                                                       // 經過時間; 錄製中每秒重新取得
}
data class RecoveryInfo(val startedAt: Long, val distanceM: Double)
sealed interface RecOutcome {                                                            // file 與 source 為路線指稱; source 為接續錄製的原檔, 新錄製時為 null
    data class Saved(val file: String, val name: String, val source: String?) : RecOutcome
    data class SaveFailed(val error: ErrorCode, val name: String) : RecOutcome           // name 為輸入的名稱, 供重新顯示對話框
    data class Discarded(val source: String?) : RecOutcome
    data class StartFailed(val error: ErrorCode) : RecOutcome
    data object ResumeDenied : RecOutcome
    data class WriteFailed(val error: ErrorCode) : RecOutcome
}
sealed interface RecAlert {
    data object LocationOff : RecAlert
    data class NoFix(val minutes: Int) : RecAlert
    data object WriteFailed : RecAlert
}
sealed interface StatsTarget {
    data class Saved(val file: String) : StatsTarget
    data object Recording : StatsTarget                                                  // 本次錄製
    data object Editing : StatsTarget                                                    // 編輯中的規劃路線
}
enum class MapMode { MAP, EDITING, MEASURE, SYMBOL }                                     // 地圖狀態, 編輯, 量測, 符號說明
data class MapStatus(val mode: MapMode, val hasDialog: Boolean, val isCalculating: Boolean)   // hasDialog 不含匯入自己的對話框
sealed interface ImportDialog {
    data object Reading : ImportDialog
    data class Name(val name: String, val kind: PathKind, val problem: TimeProblem?,             // problem 不為 null 時只能選 PLAN
                    val isError: Boolean, val isSaving: Boolean) : ImportDialog                    // isError 為名稱重複
    data class Failed(val title: String, val message: String) : ImportDialog
}
```

`MapDataItem` 為表 8-1 的一個項目, 內含項目的代碼, 各檔案依順序的網址, 解壓縮時取出的檔案與驗證條件, 由 `MapDataCatalog` 提供. `ManifestItem` 為地圖資料清單 `items` 的一筆 ([§2.4](#sec-2-4)). `TraceCodec` 的 `Header` 與 `Record` 對應[表 2-1](#tab-2-1) 的檔頭與[表 2-2](#tab-2-2) 的各種紀錄, 未知種類的紀錄以原文保留; `Parsed` 為兩者的組合. `ErrorCode` 為 [§4.6](#sec-4-6) 的錯誤代碼, `CoordFormat` 為 PES 表 4-5 的五種格式. 只在一個介面使用的列舉與資料型別, 其值與欄位寫於該介面的註解.

錄製服務內的模組只由錄製服務呼叫, 皆在錄製服務的專用執行緒上執行 ([§7.4](#sec-7-4)):

```kotlin
class FixGate {
    fun offer(fix: LocationFix): List<LocationFix>   // 依 §5.1 判定; 回傳此時應寫入的點 (0 至 2 個, 含暫緩後確認的跳點)
    fun reset(anchor: LocationFix?)                  // 開始, 繼續錄製或恢復時呼叫; anchor 為上一個寫入點, 新錄製為 null
    val provisional: LocationFix?                    // 寫入第一點之前的暫定起點
}
class RecordingSession(store: PathStore, newTotals: () -> RunningTotals, onWriteFailed: () -> Unit) {
    val recordingIntervals: List<LongRange>          // 本行程中錄製中的期間; 進行中者以 Long.MAX_VALUE 結束
    fun startNew(); fun startContinuation(file: String); fun recover()
    fun pause(); fun resume(); fun save(name: String); fun discard()
    fun onFix(fix: LocationFix)
    fun addPhotos(photos: List<PhotoKey>); fun describePhoto(photo: PhotoKey, text: String?); fun removePhoto(photo: PhotoKey)
}
class RecordingAlerts(scope: CoroutineScope, clock: () -> Long, onStarted: (RecAlert) -> Unit) {   // onStarted 於每個異常開始時呼叫一次
    fun onFix(); fun onServiceEnabled(enabled: Boolean); fun onWriteFailed(); fun onResumed()
    fun onPaused()                                   // 停止定位訊號中斷的計時 (§5.1)
    fun onEnded()                                    // 轉為未錄製, 全部的異常結束
    val active: StateFlow<Set<RecAlert>>             // 目前的異常
}
class PhotoWatcher(album: PhotoAlbum, scope: CoroutineScope, onAdded: (List<PhotoKey>) -> Unit) {
    suspend fun latestPhotoId(): Long                      // 相簿中照片最大的 _ID; 無法查詢時為 0
    fun start(sinceId: Long)                               // 開始監看 _ID 較大的照片
    fun stop()                                             // 停止監看; 之後不再呼叫 onAdded
    fun setRecordingIntervals(intervals: List<LongRange>)  // 本行程中錄製中的期間 (§5.4.2)
    suspend fun checkNow()                                 // 查詢一次, 並等待查得的照片加入
}
```

- `RecordingSession` 的各函數沒有回傳值, 結果寫入 `RecordingStatus`. 狀態不符的呼叫沒有作用.
- `FixGate.offer` 沒有錯誤; 不合格的定位回傳空清單. 以同一個定位重複呼叫, 第二次因間距不足回傳空清單.
- `RecordingAlerts` 的各函數沒有錯誤. `onFix` 於收到任何一個定位時呼叫, 不限於寫入的點. 同一異常持續期間重複呼叫, 不再發出異常通知 (§5.1 的同一次異常).
- `PhotoWatcher.start` 在已監看時先停止再開始. 相簿無法查詢時不中止監看, 下次查詢時再處理.

下載服務內的模組:

```kotlin
class Downloader {
    // 依序嘗試 urls, 下載到 target 旁的 .part, 完成並通過 verifier 後改名為 target. progress 回報已下載的位元組數.
    suspend fun download(urls: List<String>, target: File, progress: Progress, verifier: Verifier): Completed  // Completed 含 lastModified 與大小
}
class MapDataInstaller {
    // 在 versionDir 下載並安裝一個項目, 寫入完成標記 (§3.4); 回傳清單的一筆.
    suspend fun install(item: MapDataItem, versionDir: File, onProgress: (InstallProgress) -> Unit): ManifestItem
}
class MapUpdateChecker {
    suspend fun check(items: List<String>): List<ItemCheck>   // §8.4; 同時回傳下載量與解壓縮後的大小 (§8.3)
}
```

- `Downloader.download` 的錯誤為 `NET_UNREACHABLE`, `HTTP_ERROR`, `NET_INTERRUPTED`, `FILE_CORRUPT` 與 `NO_SPACE` ([§8.2](#sec-8-2)). 協程被取消時停止下載, `.part` 保留. 目標已存在而重複呼叫時重新下載並取代.
- `MapDataInstaller.install` 的錯誤為上述各項. 版本資料夾已有相符的完成標記時不下載, 直接回傳 ([§3.4](#sec-3-4)).
- `MapUpdateChecker.check` 不拋出錯誤; 個別項目查詢失敗時該項為 `CHECK_FAILED`, 全部失敗由呼叫者判定為 `NET_UNREACHABLE`. 重複呼叫重新查詢網站.

路線檔案存取元件與其他共用模組:

```kotlin
object TraceCodec {
    fun read(input: Reader): Parsed?                  // 路線檔案的檔頭與紀錄 (§2.1); 檔頭無效時為 null
    fun readUnfinished(input: Reader): Parsed?        // 同上, 但不要求 name 與 createdAt, 供錄製暫存檔與草稿使用
    fun write(out: Writer, header: Header, records: List<Record>)
    fun line(record: Record): String                  // 一筆紀錄的一行
}
fun Parsed.toSavedPath(kind: PathKind, createdAt: Long): SavedPath?   // 不是路線時為 null
fun SavedPath.parts(): List<List<LatLong>>            // 各不相連的部分
val SavedPath.activityAt: Long                        // 活動日期 (§2.1.1)
fun photoPosition(sections: List<TrackSection>, takenAt: Long): LatLong?      // §5.4.3 的照片位置
object PathName {                                     // §4.2.7 的名稱規則
    const val MAX_LENGTH = 50
    fun length(text: String): Int; fun take(text: String, count: Int): String
    fun trim(text: String): String; fun isSame(a: String, b: String): Boolean
}
fun exportFileName(name: String, suffix: String): String                       // §3.2
object GpxImporter { fun parse(input: InputStream): GpxContent }               // §4.4
fun GpxContent.toSavedPath(name: String, createdAt: Long, kind: PathKind): SavedPath   // 依表 4-7 之後的規則轉換
fun GpxContent.timeProblem(): TimeProblem?                                    // 不能匯入為錄製軌跡的原因, 可以時為 null
enum class TimeProblem { NONE, PARTIAL, REVERSED }
fun GpxContent.suggestedName(displayName: String?): String                     // 名稱欄的預填
object GpxExporter { fun write(path: SavedPath, out: OutputStream, dem: DemElevation) }   // §4.5
object SlopeSampler {
    const val SPACING_M = 30.0
    fun sample(part: List<LatLong>, dem: DemElevation): SlopeProfile           // §5.2 的取樣與分級
    fun extend(previous: SlopeProfile, part: List<LatLong>, dem: DemElevation): SlopeProfile   // 只續算新增的點
}
object SlopeScale {
    fun classOf(slopeDeg: Float): SlopeClass
    fun color(slope: SlopeClass): Int                  // UX 表 3-4 的色值, 不隨深色模式改變
}
@Composable fun ElevationProfileChart(stats: TraceStats, marks: List<ProfileMark>, axis: Axis, cursor: Int?,
    colors: ChartColors, onCursor: (Int?) -> Unit,
    onMark: (ProfileMark) -> Unit,                    // 點選地點的標記, 或拖曳到它的附近 (§5.10)
    markDescription: (ProfileMark) -> String,         // 地點標記的朗讀文字
    onInfoFits: (Boolean) -> Unit,                    // 游標資訊方塊能否放在圖面內
    modifier: Modifier = Modifier, info: @Composable () -> Unit)   // info 為游標資訊方塊的內容
```

- `TraceCodec` 的讀取只拋出底層串流的讀取錯誤, 不能解析的行依 [§2.1.2](#sec-2-1-2) 捨棄. `write` 只拋出底層串流的寫入錯誤. 兩者由 `PathStore` 轉為 [§4.6](#sec-4-6) 的代碼.
- `GpxImporter.parse` 的錯誤為 `GPX_INVALID` 與 `GPX_TOO_FEW_POINTS` ([§4.4](#sec-4-4)); 讀取串流的錯誤為 `SOURCE_UNREADABLE`.
- `GpxExporter.write` 只拋出底層串流的寫入錯誤; 高程資料無法讀取時省略海拔, 不是錯誤.
- `ElevationProfileChart` 在 `stats` 或 `axis` 改變時, 可見範圍回到整條路線.
- `SlopeSampler` 與 `ElevationProfileChart` 沒有錯誤; 高程資料無法讀取時, 取樣點的海拔與坡度為 `null`. `extend` 收到的點與 `previous` 的前段不同時, 改為整條重新取樣.

主 Activity 內的狀態持有者供畫面與其他狀態持有者呼叫的函數, 以及它們所需的介面如下 ([§6.8](#sec-6-8)). 除 `GpxSource` 外, 皆在負責畫面的執行緒上呼叫, 讀寫檔案的部分自行移到背景執行緒.

```kotlin
sealed interface Screen {                         // 畫面堆疊的一個項目 (§6.3)
    data object Download : Screen; data object Map : Screen; data object Files : Screen; data object Preflight : Screen
    data class Stats(val target: StatsTarget) : Screen
    data class Photos(val file: String?, val photos: List<PhotoKey>, val current: PhotoKey) : Screen   // file 為 null 時是本次錄製
}
class ScreenNavigator {
    val stack: StateFlow<List<Screen>>; val current: Screen?
    fun reset(root: Screen)                       // 以下載畫面或地圖畫面取代整個堆疊
    fun open(screen: Screen)                      // 與最上層相同時沒有作用
    fun close(): Boolean; fun closeToMap()        // 只剩堆疊的底時 close 沒有作用, 回傳 false
    fun downloadCompleted(showPreflight: Boolean)
    fun showPhoto(photo: PhotoKey)                // 照片檢視畫面切換到另一張
    fun photoRemoved(photo: PhotoKey)             // 改為顯示下一張或前一張; 全部移除時關閉 (§5.4.4)
    fun renamed(old: String, new: String)         // 堆疊中指向 old 的項目改用 new; 沒有這種項目時沒有作用
}

class OpenedPaths(scope: CoroutineScope, store: PathStore, hasFileAccess: () -> Boolean) {
    val paths: StateFlow<List<OpenedPath>>        // 由下層到上層
    val shown: SharedFlow<String>                 // 使用者開啟的路線的指稱, 供地圖框住
    suspend fun restore()                         // 依已開啟路線的清單恢復 (§2.8); 成功之前不寫入清單
    suspend fun open(file: String)                // 加入為最上層; 已開啟者移到最上層. 錯誤: NOT_FOUND, UNREADABLE, NO_ACCESS
    fun close(file: String); fun closeAll()       // 沒有開啟時沒有作用
    fun deleted(file: String)
    suspend fun renamed(old: String, new: String)
    suspend fun reload(file: String)              // 重新讀取路線檔案, 含照片; 檔案不存在時移出地圖, 其他錯誤時保留原內容, renamed 亦同
    suspend fun dropMissing()                     // 移出檔案已不在原處的路線 (§2.8)
    suspend fun replaced(source: String?, saved: String)   // 編輯或錄製儲存後, 以 saved 取代 source (null 為新檔) 並成為最上層
    fun takeOut(file: String); suspend fun putBack(file: String)   // 接續錄製開始時移出原檔, 沒有儲存時放回 (§2.8)
    fun nextPass(file: String)                    // topPass 加 1, 超過最大次數時回到 1 (§5.9). 沒有重複經過時沒有作用
}

class PlanEditor(scope: CoroutineScope, store: PathStore, opened: OpenedPaths, routing: PlanRouting, host: PlanHost,
                 measure: (List<List<LatLong>>) -> PlanTotals) {        // measure 計算距離與爬升
    val state: StateFlow<PlanState?>              // 編輯或量測的內容與按鍵; 不在兩者時為 null
    val dialog: StateFlow<PlanDialog?>            // 草稿, 放棄, 儲存與失敗的對話框
    val isStarting: StateFlow<Boolean>            // 進入編輯或量測的途中
    fun startNew(); fun startEdit(file: String)   // 進入編輯; 已在編輯時沒有作用. startEdit 的錯誤以 dialog 告知
    fun startMeasure()                            // 按 "量測"
    fun endMeasure()
    suspend fun offerDraft()                      // 有草稿時顯示 "未儲存的規劃"; 無效時刪除並告知
    fun resumeDraft(); fun discardDraft()         // "未儲存的規劃" 對話框的兩鍵
    fun onKey(key: PlanKey)                       // 按鍵列: 加入一點, 取消一點, 統計, 儲存, 放棄編輯, 結束
    fun back(): Boolean                           // 返回鍵; 已處理時回傳 true
    fun current(): SavedPath?                     // 編輯中的內容, 供統計畫面使用
    fun overwrite()                               // "存檔": 以原名稱更新原檔
    fun askCopyName()                             // "另存新檔": 改為輸入名稱
    fun save(name: String)                        // 以輸入的名稱存成新檔; 原檔不變
    fun confirmDiscard(); fun closeDialog()
}
interface PlanHost {                              // PlanEditor 所需的畫面操作
    fun crosshair(): Crosshair?                   // 準心的位置與 48 dp 的地面距離
    fun frame(points: List<LatLong>); fun openStats()
    suspend fun requireFiles(): Boolean; fun showMessage(text: String)
}
interface PlanRouting {                           // 以已安裝的路網資料呼叫 RouteCalculator
    suspend fun isReadable(): Boolean
    suspend fun snap(p: LatLong, maxSnapM: Double): RouteResult
    suspend fun route(from: LatLong, to: LatLong, maxSnapM: Double): RouteResult
}

class FileManagerState(scope: CoroutineScope, navigator: ScreenNavigator, settings: AppSettings, store: PathStore,
                       opened: OpenedPaths, showMessage: (String) -> Unit,
                       onRenamed: suspend (String, String) -> Unit,    // 原指稱與新指稱 (§6.8)
                       descriptions: PhotoDescriptionEditor,
                       reader: PhotoReader, videoPhotos: suspend (String) -> VideoPhotos?,
                       searchPhotos: suspend (String) -> PhotoSearchResult,
                       makeVideo: (String, Int, List<PhotoKey>) -> Unit) {   // 三者為 ExportCoordinator 的函數
    val list: StateFlow<FileList>                 // 分頁, 排序, 關鍵字, 各分頁數量, 列, 無法讀取的檔案數與載入狀態
    val dialog: StateFlow<FileDialog?>            // 改名, 刪除確認, 搜尋照片, 製作影片與失敗
    fun filesChanged()                            // 其他畫面改變了路線檔案 (§6.8); 畫面開啟時重新掃描
    fun renamed(old: String, new: String)         // 照片的寫入使指稱改變 (§4.2.7); 更新對話框的對象, 並重新掃描
    fun search(query: String); fun selectKind(kind: PathKind); fun selectSort(sort: ManagerSort)
    fun open(path: PathSummary); fun openStats(path: PathSummary)
    fun askRename(path: PathSummary); fun rename(name: String)
    fun askDelete(path: PathSummary); fun delete(); fun dismissDialog()
    fun askVideo(file: String)                    // 讀取照片後顯示 "搜尋照片" 或 "製作影片" 對話框 (§5.4.6); 讀取期間切換畫面時不顯示
    fun searchPhotos(); fun skipPhotoSearch()     // "搜尋照片" 對話框的 "搜尋" 與 "不搜尋"
    fun setVideoLength(seconds: Int); fun toggleVideoPhoto(photo: PhotoKey); fun describeVideoPhoto(photo: PhotoKey)
    fun selectAllVideoPhotos(); fun selectNoVideoPhotos(); fun startVideo()
}

class StatsScreenState(scope: CoroutineScope, settings: AppSettings, source: StatsSource,
                       showMessage: (String, SnackbarAction?) -> Unit) {
    val ui: StateFlow<StatsUi>
    val placeFailure: StateFlow<String?>          // 地點寫入失敗的原因
    val savedTarget: StatsTarget.Saved?           // 存成圖片的對象; 顯示的不是已儲存的路線時為 null
    fun show(target: StatsTarget?)                // 顯示對象; null 為畫面已關閉
    fun selectAxis(axis: Axis)
    fun moveCursor(sample: Int?); fun moveCursorTo(mark: ProfileMark)
    fun removePlace(); fun dismissPlaceFailure()   // 移除後的限時訊息附 "復原"
    suspend fun renamed(old: String, new: String) // 檔案已改名, 之後的復原寫入新指稱
}
interface StatsSource {                           // StatsScreenState 取得內容的來源
    val placeIndex: StateFlow<PlaceIndexState>
    fun editing(): SavedPath; fun recording(): RecordingSnapshot   // 編輯中與本次錄製目前的內容
    fun isBeingRecorded(file: String): Boolean    // 接續錄製中的原檔, 不能移除地點
    suspend fun load(file: String): SavedPath
    suspend fun replace(file: String, path: SavedPath): String
    suspend fun onReplaced(file: String, saved: String)
    fun compute(path: SavedPath): TraceStats
    fun places(): List<Place>?
}

class ImportCoordinator(scope: CoroutineScope, navigator: ScreenNavigator, store: PathStore, opened: OpenedPaths,
                        host: ImportHost) {
    val dialog: StateFlow<ImportDialog?>
    fun receive(source: GpxSource, isPicked: Boolean = false)   // 三種來源的單一入口 (§6.4); 處理中再呼叫時, 新的取代舊的
    suspend fun importPending()                   // 主 Activity 每次建立後, 第一次進入地圖畫面時呼叫; 使用者處理完畢後回傳
    fun setMapStatus(status: MapStatus)           // 地圖畫面的情形 (§6.8)
    fun cancelReading(); fun select(kind: PathKind); fun confirm(name: String); fun cancel(); fun dismissFailure()   // select 選擇種類, 不能匯入的種類沒有作用
}
interface GpxSource {                             // 皆不可在主執行緒呼叫
    fun displayName(): String?; fun size(): Long?; fun open(): InputStream
}
class UriGpxSource(resolver: ContentResolver, uri: Uri) : GpxSource
fun gpxUriOf(intent: Intent): Uri?                // 不是開啟或分享 GPX 檔的 intent 時為 null
interface ImportHost {
    fun hasFileAccess(): Boolean; suspend fun requireFileAccess(): Boolean
    fun leaveMapMode(); fun showMessage(text: String)
}

class PathImage(context: Context) {
    fun create(path: SavedPath): ByteArray        // PNG 的內容; 不可在主執行緒呼叫, 失敗時拋出 JiudgeException
}
class ExportCoordinator(scope: CoroutineScope, store: PathStore, opened: OpenedPaths, album: PhotoAlbum, reader: PhotoReader,
                        pngOf: (SavedPath) -> ByteArray, host: ExportHost, settings: AppSettings,
                        onRenamed: suspend (String, String) -> Unit) {   // pngOf 為 PathImage.create; settings 提供尚未告知的影片製作結果 (§2.11)
    fun exportGpx(file: String); fun shareGpx(file: String); fun saveImage(target: StatsTarget)   // target 不是已儲存的路線時不生效
    suspend fun videoPhotos(file: String): VideoPhotos?       // 可放入影片的照片 (§5.4.6); 使用者沒有授予檔案存取權時為 null
    suspend fun searchPhotos(file: String): PhotoSearchResult // 搜尋照片並加入錄製軌跡 (§5.4.6)
    fun makeVideo(file: String, lengthSec: Int, photos: List<PhotoKey>)   // lengthSec 為不含照片的秒數; photos 為選取的照片, 可以為空
    val busy: StateFlow<Boolean>                  // 匯出, 分享或存成圖片進行中
    val failure: StateFlow<ExportFailure?>; fun dismissFailure()   // 匯出或分享失敗的對話框
    val videoFailure: StateFlow<String?>; fun dismissVideoFailure()   // 影片製作失敗的原因
    fun tellVideoResult()                         // 告知尚未告知的影片製作結果 (§6.5); 沒有時沒有作用
    fun showExports()                             // 使用者點選完成的通知: 開啟匯出子資料夾, 清空結果 (§4.3.1)
    val dialog: StateFlow<ExportDialog?>          // 匯出的檔名已存在時的對話框
    fun replace(); fun autoNumber(); fun askName(); fun rename(name: String); fun cancel()   // 對話框的選擇; 沒有對話框時不生效
}
data class ExportFailure(val isSharing: Boolean, val reason: String)   // isSharing 決定對話框的標題
sealed interface ExportDialog {
    data class Exists(val fileName: String, val numbered: String)   // 已存在的檔名, 自動編號的檔名
    data class Rename(val name: String, val isError: Boolean)       // 不含副檔名; isError 為 name 也已存在
}
interface ExportHost {
    suspend fun requireFileAccess(): Boolean; fun shareGpx(file: File)
    fun openFolder(dir: File): Boolean            // §4.3.1; 無法開啟時為 false
    fun startVideo(file: String, target: String, lengthSec: Int, photos: List<PhotoKey>)   // 送出影片製作服務的 start (§4.1.3)
    fun showMessage(text: String, action: SnackbarAction?)
}
```

`ExportCoordinator` 同一時間只進行匯出 GPX, 分享 GPX 與存成圖片三者之一. 進行中 `busy` 為 `true`, 畫面上這三項的按鍵與選單項目停用; 仍被呼叫時不生效. 匯出的檔名已存在時, 等待使用者選擇的期間 `busy` 維持 `true`, 選擇之後才寫入檔案. 存成圖片與製作影片以相同的對話框詢問. 檔案管理畫面與路線卡選擇 "製作影片" 時, 皆由 `FileManagerState.askVideo` 先呼叫 `videoPhotos`. 取得結果後的流程依 [§5.4.6](#sec-5-4-6). 沒有照片時, "製作影片" 對話框只有影片長度的設定. 使用者按 "開始製作" 後, 以設定的秒數與選取的照片呼叫 `makeVideo`. 秒數與選取的狀態由 `FileManagerState` 持有, 對話框關閉後捨棄 (PES §10.4). 影片製作由影片製作服務管理, 不受 `busy` 限制, 依 [§4.1.3](#sec-4-1-3). 製作中, 或前一次 `makeVideo` 尚未送出命令時, 再次呼叫不生效. 三者的錯誤依 [§4.5](#sec-4-5) 與 [§4.6](#sec-4-6).

### <a id="sec-4-2-12"></a>4.2.12 照片的介面

照片在程式中以檔名與拍攝時刻識別, 型別為 `PhotoKey`. 相簿照片元件, 以及主 Activity 內處理照片的模組, 其介面如下:

```kotlin
data class PhotoKey(val file: String, val takenAt: Long)                       // photo 紀錄的 file 與 t
data class PathPhoto(val key: PhotoKey, val description: String?,              // 路線上的一筆照片紀錄
                     val fromSource: Boolean)                                  // 接續錄製時來自原檔者為 true, 其餘為 false
data class RecordedPhoto(val photo: PathPhoto, val at: LatLong?)               // 本次錄製的照片與位置; 尚未寫入任何點時 at 為 null
data class AlbumPhoto(val key: PhotoKey, val id: Long, val modifiedAt: Long)   // 相簿中的一張照片; id 為 _ID, modifiedAt 為 DATE_MODIFIED
data class PhotoMark(val photo: PathPhoto, val album: AlbumPhoto, val at: LatLong)   // 在相簿中找到的照片與它在路線上的位置
data class PhotoEdit(val photo: PhotoKey, val isRemoval: Boolean, val error: ErrorCode?)   // error 為 null 時成功
data class NewPhotos(val photos: List<AlbumPhoto>, val rejectedIds: Set<Long>) // rejectedIds 為判定不須加入的照片
data class VideoPhoto(val album: AlbumPhoto, val description: String?)
data class VideoPhotos(val photos: List<VideoPhoto>,                            // 可讀取的照片, 依拍攝時刻排列
                       val canSearch: Boolean,                                 // true 時先詢問是否搜尋
                       val canDescribe: Boolean,                               // 接續錄製中的原檔為 false
                       val albumError: ErrorCode?)                             // 相簿無法查詢的原因; 不為 null 時 photos 為空, canSearch 為 false; 搜尋之後的呼叫不告知它 (§5.4.6)
data class AddedPhotos(val file: String, val count: Int)                       // file 為寫入後的路線指稱
sealed interface PhotoSearchResult {
    data class Added(val file: String, val count: Int) : PhotoSearchResult      // count 為 0 時沒有找到照片
    data class SearchFailed(val error: ErrorCode) : PhotoSearchResult           // 相簿無法查詢
    data class SaveFailed(val error: ErrorCode) : PhotoSearchResult             // 路線檔案無法讀取或寫入
}

class PhotoAlbum(context: Context) {                            // observe 以外不可在主執行緒呼叫
    fun find(photos: Collection<PhotoKey>): Map<PhotoKey, AlbumPhoto>       // §5.4.3; 找不到的照片不在結果中
    fun newCameraPhotos(sinceId: Long, handled: Set<Long>): NewPhotos       // _ID 大於 sinceId 且不在 handled 中的照片 (§5.4.2)
    fun cameraPhotosIn(periods: List<LongRange>): List<AlbumPhoto>          // 拍攝時刻在任一期間之內的相機照片 (§5.4.6)
    fun latestId(): Long                                        // 照片最大的 _ID; 沒有照片時為 0
    fun observe(onChange: () -> Unit): AutoCloseable            // 相簿改變時呼叫, 執行緒不定; close 後停止
}
class PhotoReader(context: Context) {                           // 不可在主執行緒呼叫
    fun load(photo: AlbumPhoto, maxSide: Int): Bitmap           // 轉正的照片, 長邊取樣至不低於 maxSide
    fun load(file: File, maxSide: Int): Bitmap                  // 同上, 讀取影片快照中的照片檔
    fun thumbnail(photo: AlbumPhoto, px: Int): Bitmap           // 照片中央的正方形, 縮小為邊長 px
    fun isReadable(photo: AlbumPhoto): Boolean                  // 以縮小的解碼確認能否讀取
    fun copyTo(photo: AlbumPhoto, target: File)                 // 照原樣複製到影片的快照, 不轉正
}

class PhotoLookup(scope: CoroutineScope, album: PhotoAlbum, paths: OpenedPaths) {
    val opened: StateFlow<Map<String, List<PhotoMark>>>         // 各條已開啟的路線的照片, 鍵為路線指稱, 依拍攝時刻排列
    val recording: StateFlow<List<PhotoMark>>                   // 本次錄製的照片; 未錄製時為空
    fun start(); fun stop()                                     // 主 Activity 進入 onStart 與 onStop 時呼叫
    fun refresh()                                               // 重新尋找全部的照片; MainActivity 於取得檔案存取權時呼叫 (§5.4.3)
}
class PhotoDescriptionEditor(scope: CoroutineScope, store: PathStore, opened: OpenedPaths,
                             onRenamed: suspend (String, String) -> Unit,       // 原指稱與新指稱 (§4.2.7)
                             describeRecorded: (PhotoKey, String?) -> Unit) {   // 送出錄製服務的 describePhoto 命令 (§4.1.2)
    val dialog: StateFlow<DescriptionDialog?>
    val saved: SharedFlow<SavedDescription>                     // 描述寫入完成
    fun open(file: String?, photo: PathPhoto)                   // file 為路線指稱, 本次錄製時為 null
    fun save(text: String); fun cancel(); fun dismissFailure()
}
data class SavedDescription(val file: String?, val photo: PhotoKey, val text: String?)   // file 為寫入後的路線指稱, 本次錄製時為 null
data class DescriptionDialog(val text: String, val isSaving: Boolean, val failure: ErrorCode?)   // text 為開啟時的描述
class PhotoViewerState(scope: CoroutineScope, navigator: ScreenNavigator, lookup: PhotoLookup,
                       descriptions: PhotoDescriptionEditor, store: PathStore, opened: OpenedPaths,
                       removeRecorded: (PhotoKey) -> Unit,      // 送出錄製服務的 removePhoto 命令 (§4.1.2)
                       onRenamed: suspend (String, String) -> Unit) {
    val ui: StateFlow<PhotoViewerUi>                            // 照片與描述, 目前的一張, 移除的確認, 移除中與失敗
    fun showPhoto(photo: PhotoKey)                              // 使用者滑動到另一張
    fun describe(photo: PhotoKey)                               // 開啟 "照片描述" 對話框
    fun requestRemove(photo: PhotoKey); fun confirmRemove(); fun cancelRemove(); fun dismissFailure()
}
```

各介面的錯誤與重複呼叫的結果如下:

- `PhotoAlbum` 的查詢失敗時為 `SOURCE_UNREADABLE`, 沒有檔案存取權時為 `NO_ACCESS`. 每次呼叫皆重新查詢, 不保存結果. 單張照片所需的 EXIF 無法讀取不是錯誤, `find` 視為不相符, `newCameraPhotos` 不列入 `rejectedIds`, `cameraPhotosIn` 略過該張.
- `ExportCoordinator.videoPhotos` 的錯誤為 `NOT_FOUND`, `UNREADABLE`, `NO_ACCESS` 與 `IO_ERROR`, 皆指路線檔案無法讀取. 相簿無法查詢不是錯誤, 以 `albumError` 回報. 重複呼叫時重新讀取與尋找.
- `ExportCoordinator.searchPhotos` 不拋出錯誤, 以 `PhotoSearchResult` 分辨搜尋失敗與儲存失敗, 因為兩者的錯誤代碼可能相同而訊息不同. 重複呼叫時, 已加入的照片不重複加入.
- `PhotoReader` 在照片已不存在時為 `NOT_FOUND`, 沒有檔案存取權時為 `NO_ACCESS`, 記憶體不足時為 `OUT_OF_MEMORY`, 其餘無法開啟或解碼的情形為 `SOURCE_UNREADABLE`. `isReadable` 沒有錯誤. `copyTo` 另有寫入的錯誤.
- `PhotoLookup` 沒有錯誤. 查詢為 `NO_ACCESS` 時視為找不到照片 ([§4.3.4](#sec-4-3-4)). 其他失敗時沿用上一次的結果, 沒有上一次的結果時視為找不到. `start` 與 `stop` 重複呼叫沒有作用, `refresh` 可由任何執行緒呼叫.
- `PhotoDescriptionEditor.save` 的錯誤為 `PathStore.describePhoto` 的錯誤, 或 `RecordingStatus.photoEdit` 帶回的錯誤, 皆以 `dialog` 的 `failure` 告知. 儲存中再次呼叫沒有作用. `open` 指定的照片來自接續錄製中的原檔時沒有作用, 畫面上的按鍵已停用.
- `PhotoViewerState.confirmRemove` 對已儲存的路線呼叫 `PathStore.removePhoto`, 對本次錄製送出 `removePhoto` 命令並等待 `RecordingStatus.photoEdit`. 失敗時顯示 "移除失敗" 的對話框, 照片維持原狀 (PES §9.8). 移除中再次呼叫沒有作用.
- 等待 `RecordingStatus.photoEdit` 期間錄製結束時, 命令沒有作用, 不會有結果 ([表 4-2](#tab-4-2)). `PhotoViewerState` 與 `PhotoDescriptionEditor` 因此同時觀察 `RecordingStatus.state`, 轉為未錄製時停止等待, 不告知錯誤, 對話框關閉, `saved` 不發出.

## <a id="sec-4-3"></a>4.3 對外介面

### <a id="sec-4-3-1"></a>4.3.1 主 Activity 接收的 intent

`MainActivity` 的啟動模式為 `singleTask`, 並宣告自行處理設定變更 (AD-16). 它接收[表 4-5](#tab-4-5) 的 intent; 行程中已存在時由 `onNewIntent` 接收.

> <a id="tab-4-5"></a><small>表 4-5. 主 Activity 接收的 intent</small>

| 來源 | intent | 處理 |
|---|---|---|
| 啟動器 | `ACTION_MAIN`, `CATEGORY_LAUNCHER` | 依 `LaunchCoordinator` 顯示第一個畫面 |
| 其他 App 以 "開啟檔案" 開啟 GPX 檔 | `ACTION_VIEW`, scheme 為 `content` 或 `file`, MIME 為 `application/gpx+xml`, `application/gpx`; 或 MIME 為任意而路徑以 `.gpx` 或 `.GPX` 結尾 | 交給 `ImportCoordinator` |
| 其他 App 以 "分享" 傳來 GPX 檔 | `ACTION_SEND`, MIME 為 `application/gpx+xml`, `application/gpx`, `application/xml`, `text/xml`, `application/octet-stream`, 內容在 `EXTRA_STREAM` | 交給 `ImportCoordinator`. 內容不是 GPX 時依 [§4.4](#sec-4-4) 顯示格式錯誤 |
| 錄製, 下載與影片的通知 | 以 `PendingIntent.getActivity` 指向 `MainActivity`, 無 action | 回到 Jiudge, 顯示目前的畫面 |
| 已暫停的錄製通知的 "繼續錄製", 沒有精確定位或背景定位時 | action `io.github.nexgus.jiudge.action.RESUME_RECORDING` | 由 `PermissionCoordinator` 要求權限, 取得後向錄製服務送出 `resume()` (PES §9.3) |
| 影片製作完成的通知 | action `io.github.nexgus.jiudge.action.SHOW_EXPORTS` | 開啟影片所在的資料夾 (PES §10.4) |

intent 中的檔案由 `gpxUriOf` 取出, 經 `UriGpxSource` 交給 `ImportCoordinator`. 由最近使用的 App 清單返回時系統重送的 intent (帶 `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`) 忽略, 使同一個檔案不重複匯入. 開啟或讀取失敗時為 `SOURCE_UNREADABLE`. `ACTION_SEND` 帶有多個檔案 (`ACTION_SEND_MULTIPLE`) 不在接收之列.

主 Activity 另以 intent 開啟系統的畫面 (時機見[第 9 章](#sec-9)), 包括所有檔案存取權的設定頁 (`Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`), Jiudge 的應用程式資訊頁 (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`), 通知設定頁 (`Settings.ACTION_APP_NOTIFICATION_SETTINGS`), 定位設定頁 (`Settings.ACTION_LOCATION_SOURCE_SETTINGS`), 電池用量限制的系統對話框 (`Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), 檔案挑選器 (`Intent.ACTION_OPEN_DOCUMENT`, MIME 為 `*/*`), 分享選單 (`Intent.createChooser` 包住 `ACTION_SEND`), 以及匯出子資料夾. 手機沒有對應的設定頁時, 開啟系統設定的首頁 (`Settings.ACTION_SETTINGS`).

開啟匯出子資料夾時 (PES §10.1, §10.3, §10.4), 以 `ACTION_VIEW` 送出 Android 的外部儲存空間文件提供者的資料夾位址, 即 `DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents/Jiudge/exports")`, 型別為 `DocumentsContract.Document.MIME_TYPE_DIR`. 手機上可以處理它的檔案管理程式即開啟該資料夾. 沒有這種程式, 或系統拒絕開啟時, 以限時訊息告知檔案的位置 ([表 6-3](#tab-6-3)). 未採用分享選單, 因為使用者要對檔案做什麼由使用者決定.

### <a id="sec-4-3-2"></a>4.3.2 服務接收的 intent

三個服務皆不匯出 (`android:exported="false"`), 只接收 Jiudge 自己的 intent, 即 [§4.1](#sec-4-1) 的命令. 由通知送出的命令如下:

- 下載與更新的通知上的 "取消", 以 `PendingIntent.getService` 送出 `DownloadService` 的取消命令.
- 已暫停的錄製通知上的 "繼續錄製", 以 `PendingIntent.getService` 送出 `RecordingService` 的繼續命令. 錄製服務在已暫停時仍為前景服務, 通知的按鍵送出的命令因此可以送達. PES §9.3 規定這時 Jiudge 不必顯示在螢幕上, 所以命令不經由主 Activity, 也不把 Jiudge 帶到螢幕上. 發出通知時沒有精確定位或背景定位者例外, 按鍵改以 `PendingIntent.getActivity` 開啟主 Activity ([表 4-5](#tab-4-5)), 因為權限只能在畫面上要求. 主 Activity 進入 `onResume` 而權限改變時, 以 `recover()` 命令使錄製服務重新發出通知.

### <a id="sec-4-3-3"></a>4.3.3 內容提供者

`ShareProvider` 繼承 `androidx.core.content.FileProvider` (屬於 `androidx.core`), authority 為 `io.github.nexgus.jiudge.share`, 不匯出, 以 `android:grantUriPermissions="true"` 宣告. 可分享的路徑只有 `{app}/share/`, 存放分享的 GPX 檔的暫存檔 (AD-18).

分享時, `ExportCoordinator` 以 `FileProvider.getUriForFile` 取得 URI, 放入 `ACTION_SEND` 的 `EXTRA_STREAM`, MIME 為 `application/gpx+xml`, 並加上 `FLAG_GRANT_READ_URI_PERMISSION`. 接收的 App 只取得該檔案的讀取權限, 權限在接收的 App 的工作結束後由系統收回. 分享的 GPX 暫存檔不在分享後立即刪除, 因為接收的 App 可能稍後才讀取; 它於下次分享 GPX 檔時被取代, 或於行程啟動時清除 ([§3.3](#sec-3-3)). 檔案不存在時, `getUriForFile` 照常回傳 URI, 接收的 App 讀取失敗; Jiudge 只在檔案寫入成功後才開啟分享選單, 無法產生檔案時以標題為「分享失敗」的對話框告知 (PES §10.2). 因此這種情形只在使用者事後刪除檔案時發生.

### <a id="sec-4-3-4"></a>4.3.4 媒體資料庫

`PhotoAlbum` 是行程內唯一查詢媒體資料庫中的照片者 (AD-20). 查詢的對象為 `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`, 取得下列欄位:

- `_ID`, 照片在媒體資料庫中的識別碼, 用於開啟照片檔, 以及在錄製期間避免重複處理. 它由各手機的媒體資料庫指派, 因此不寫入路線檔案.
- `DISPLAY_NAME`, 照片在相簿中的檔名. 沒有值的照片不加入路線, 因為之後無從尋找.
- `DATE_TAKEN`, 拍攝時刻 (epoch 毫秒), 以及 `DATE_ADDED`, 存入相簿的時刻 (epoch 秒). 兩者的用法見 [§5.4.1](#sec-5-4-1).
- `DATE_MODIFIED`, 用於判定記憶體中的縮圖是否過期.
- `OWNER_PACKAGE_NAME`, 存入照片的 App 的套件名稱, 只有 Android 10 以上提供. 它與其他欄位分開查詢, 使它無法取得時, 照片仍依其他欄位判定.
- Android 10 以上為 `RELATIVE_PATH`, Android 9 以下為 `DATA`, 用於取得照片所在的資料夾.

下列照片一律排除:

- 位於 Jiudge 資料夾之內者, 因為先前版本的照片複本與原始照片的檔名及拍攝時刻相同. 複本於啟動時刪除 ([§3.1](#sec-3-1)), 但在刪除之前, 刪除失敗時, 以及媒體資料庫更新之前, 仍可能出現在查詢的結果.
- Android 10 以上, 存入的 App 尚在寫入者 (`IS_PENDING` 為 1). 寫完時媒體資料庫會再次通知.
- Android 11 以上, 位於垃圾桶者 (`IS_TRASHED` 為 1).

相簿的改變以 `ContentResolver.registerContentObserver` 監看, 含子項目. `PhotoWatcher` 在錄製期間 (錄製中與已暫停) 監看, `PhotoLookup` 在主 Activity 的 `onStart` 至 `onStop` 之間監看.

相機 App 為能處理 `STILL_IMAGE_CAMERA`, `STILL_IMAGE_CAMERA_SECURE` 或 `IMAGE_CAPTURE` 三個 intent 之一的 App, 以 `PackageManager.queryIntentActivities` 取得. 這三個 intent 在 `AndroidManifest.xml` 的 `<queries>` 宣告, 因為 Android 11 以上只列出已宣告的對象.

照片檔以 `ContentResolver.openInputStream` 讀取, 不寫入. 查詢與讀取皆需要所有檔案存取權 (Android 10 以下為儲存權限), 沒有權限時視為找不到照片, 取得權限後於下次尋找時顯示.

### <a id="sec-4-3-5"></a>4.3.5 通知頻道

通知頻道的名稱顯示在 Android 的系統設定中, 使用者可以分別關閉. 頻道如[表 4-6](#tab-4-6), 皆在 `JiudgeApp` 啟動時建立; 先前版本的頻道 `recording_session`, `recording_session_v2`, `guidance_alert` 與 `guidance_back` 在同時刪除.

> <a id="tab-4-6"></a><small>表 4-6. 通知頻道</small>

| 頻&#8288;道&nbsp;&#8288;ID&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 名&#8288;稱&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 重&#8288;要&#8288;性 | 提&#8288;示&#8288;音&#8288;與&#8288;震&#8288;動&numsp; | 用途 | 通&#8288;知&nbsp;&#8288;ID |
|:---|:---|:---|:---|:---|:---|
| `map_data_download` | 地圖資料下載 | 低 | 無 | 首次下載與地圖更新的進度 | 1001 |
| `recording` | 錄製狀態 | 低 | 無 | 錄製中與已暫停的常駐通知 | 2001 |
| `recording_alert` | 錄製異常 | 高 | 提示音與震動 | 定位功能關閉, 定位訊號中斷, 寫入失敗 (PES 表 9-3) | 2002 |
| `video_progress` | 影片製作進度 | 低 | 無 | 製作中的常駐通知 | 3001 |
| `video_result` | 影片製作結果 | 預設 | 系統預設 | 製作完成與製作失敗 | 3002 |

`video_result` 頻道的通知以 `VISIBILITY_PUBLIC` 發出, 鎖定畫面因此顯示完整的標題與內容; 使用者在手機設定中隱藏時, 以手機的設定為準 (UX §4.7).

通知的標題與內容依[表 6-3](#tab-6-3). 同一 ID 的通知以新的內容取代舊的, 因此異常通知最多顯示一則.

錄製服務的通知依下列規則更新與移除:

- 錄製的通知在狀態, 異常或螢幕的開關改變時立即更新. 錄製中另定時更新, 螢幕開啟時每 1 秒, 螢幕關閉時每 60 秒, 內容相同時不重發. 螢幕關閉時看不到秒數, 較長的間隔可以減少耗電; 部分手機在關閉的螢幕上仍顯示通知, 因此不完全停止.
- 定位功能關閉與定位訊號中斷同時存在時, 錄製的通知顯示前者. 寫入失敗不改變錄製的通知的內容.
- 異常通知在該異常結束時移除. 仍有另一項異常時不補發.
- 使用者點選異常的通知時, 該通知移除並回到 Jiudge.

## <a id="sec-4-4"></a>4.4 GPX 匯入的欄位對應

`GpxImporter` 以 SAX 串流解析, 不把整個檔案載入記憶體. 解析前, `ImportCoordinator` 依下列順序檢查與處理:

1. 來源可以取得大小時, 大於 50 MB (52,428,800 位元組) 即不讀取, 為 `FILE_TOO_LARGE`. 取不到大小時, 讀取超過 50 MB 即停止, 同樣為 `FILE_TOO_LARGE`.
2. 來源無法開啟或讀取時為 `SOURCE_UNREADABLE`.
3. 檔案不是格式正確的 XML, 或根元素的名稱不是 `gpx` 時, 為 `GPX_INVALID`. 命名空間不檢查, 因此 GPX 1.0 與 1.1 皆接受; 文字編碼依檔案開頭 256 位元組中的位元組順序標記與 XML 宣告判定. 外部的 DTD 與實體一律以空內容代替, 解析不讀取檔案以外的資料.

元素依[表 4-7](#tab-4-7) 對應. 元素以本地名稱比對, 不論命名空間前綴.

> <a id="tab-4-7"></a><small>表 4-7. GPX 匯入的元素對應</small>

| GPX 的元素 | Jiudge 的對應 |
|---|---|
| `trk` 之下的每個 `trkseg` | 一個不相連的部分 (`sec`), 其中的點依序為 `pt` |
| 每個 `rte` | 同上, 依檔案中的順序與 `trkseg` 一同排列 |
| `trkpt`, `rtept` 的 `lat`, `lon` 屬性 | 點的緯度與經度. 任一屬性缺少, 無法解析為數字, 或超出 -90 至 90 與 -180 至 180 時, 捨棄該點 |
| `trkpt`, `rtept` 之下的 `time` | 點的時刻. 依 ISO 8601 解析, 帶時區者依其時區, 不帶時區者視為 UTC. 無法解析時視為該點沒有時間 |
| 第一個 `trk` 直屬的 `name` | 預填名稱的第一順位 |
| `metadata` 直屬的 `name` | 預填名稱的第二順位 (GPX 1.1) |
| `gpx` 直屬的 `name` | 預填名稱的第三順位 (GPX 1.0) |
| `wpt`, `ele`, 其他元素與擴充 | 不讀入 (PES §6.4) |

轉換依下列規則:

- 全部的點合計少於 2 點時為 `GPX_TOO_FEW_POINTS`.
- 點數達 2 點的檔案皆可匯入, 全部的部分, 點與時刻保留, 不減少點數, `origin` 為 `import`. 只有一點的部分照常保留. 匯入的點不寫 `wpt`.
- 不論使用者選擇哪一個種類, 寫成的檔案內容相同, 只差子資料夾.
- 使用者可以選擇的種類依時刻判定 (PES §6.4). 全部的點皆沒有時間時為 `NONE`; 部分的點沒有時間時為 `PARTIAL`; 每一點皆有時間, 而依檔案中的順序有任一點的時刻早於前一個點時為 `REVERSED`. 三者之一成立時只能匯入為規劃路線, 否則兩者皆可, 預設為錄製軌跡. 名稱重複而重新顯示對話框時保留使用者選擇的種類.
- 預填的名稱依表 4-7 的順位, 去除前後的空白後取第一個非空者; 皆沒有時為來源的顯示名稱去除最後一個副檔名. 超過 50 字時取前 50 字 (以 [§4.2.7](#sec-4-2-7) 的字數計算).
- 匯入的檔案經 `PathStore.saveNew` 寫入, `createdAt` 為匯入的時刻. 寫入的錯誤依表 4-4.

## <a id="sec-4-5"></a>4.5 GPX 匯出的欄位對應

`GpxExporter` 以 UTF-8 串流寫出 GPX 1.1, 根元素為 `<gpx version="1.1" creator="Jiudge" xmlns="http://www.topografix.com/GPX/1/1">`. 匯出與分享的內容相同 (PES §10.2). 欄位依[表 4-8](#tab-4-8) 對應.

> <a id="tab-4-8"></a><small>表 4-8. GPX 匯出的欄位對應</small>

| Jiudge 的資料 | GPX 的元素 |
|---|---|
| 名稱 | `metadata/name`; 錄製軌跡另寫入 `trk/name`, 規劃路線另寫入每個 `rte/name` |
| `createdAt` | `metadata/time` |
| 規劃路線的每個不相連的部分 | 一個 `rte`, 其中依序為該部分全部的點 (`rtept`) |
| 錄製軌跡 | 一個 `trk` |
| 錄製軌跡的每個不相連的部分 | `trk` 之下的一個 `trkseg`, 其中依序為該部分的點 (`trkpt`) |
| 點的時刻 | `trkpt/time` 或 `rtept/time`, 沒有時刻的點省略, 以 UTC 寫成 ISO 8601, 例如 `2026-12-20T08:15:30.123Z`; 毫秒為 0 時省略小數 |
| 海拔 | `ele`, 取自高程資料, 單位 m, 小數 1 位. 涵蓋範圍外或高程資料無法讀取時省略 (PES §10.1) |
| 座標 | `lat`, `lon` 屬性, 小數 7 位 |
| 點的 `wpt` 標記, 照片與其描述, 已移除的地點 | 不輸出 (PES §8.4, §9.8, §10.1) |

依 GPX 1.1 的結構描述, 元素的順序為 `metadata`, `rte`, `trk`; 點之下為 `ele`, `time`, `name`. 名稱中的 `&`, `<`, `>`, `"` 以 XML 的實體寫出, XML 不接受的控制字元略去.

匯出寫入 `{jiudge}/exports/` ([§3.2](#sec-3-2)), 分享寫入 `{app}/share/`. 兩者皆經 `SafeWrite`; 錯誤為 `NO_ACCESS`, `NO_SPACE`, `DIR_CREATE_FAILED` 與 `IO_ERROR`, 讀取路線檔案的錯誤為 `NOT_FOUND` 與 `UNREADABLE`.

## <a id="sec-4-6"></a>4.6 錯誤代碼與訊息

各介面的錯誤以[表 4-9](#tab-4-9) 的代碼表示, 定義為 Kotlin 的 `enum class ErrorCode`. 表中的訊息以[表 6-3](#tab-6-3) 的 "功能" 與 "情形" 兩欄指稱, 畫面的文字與載體依該表. 訊息帶 {原因} 者, {原因} 為表 4-9 原因文字一欄所列; 該欄為 "-" 者不以 {原因} 呈現. 原因不屬於表列各項時, {原因} 為 "無法讀寫檔案".

> <a id="tab-4-9"></a><small>表 4-9. 錯誤代碼</small>

| 代碼 | 觸發條件 | 原&#8288;因&#8288;文&#8288;字&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 使用者看到的訊息 |
| :--- | :--- | :--- | :--- |
| `NO_ACCESS` | 沒有所有檔案存取權 (Android 10 以下為儲存權限), 或讀寫時被拒 | 沒有檔案存取權 | 操作開始前為表 6-3 權限 "未取得所有檔案存取權"; 操作途中為該操作的失敗訊息 |
| `NO_SPACE` | 寫入時儲存空間不足 (`ENOSPC`) | 儲存空間不足 | 該操作的失敗訊息; 錄製中為表 6-3 錄製 "寫入失敗" 與 "異常通知" |
| `DIR_CREATE_FAILED` | Jiudge 資料夾或其子資料夾無法建立 | 無法建立資料夾 | 該操作的失敗訊息 |
| `IO_ERROR` | 其他讀寫的失敗 | 無法讀寫檔案 | 該操作的失敗訊息 |
| `NOT_FOUND` | 指定的路線檔案或照片已不存在 | 檔案已不存在 | 表 6-3 管理 "開啟失敗", "改名失敗", "刪除失敗", 匯出 "匯出或分享失敗", 影片 "製作失敗", 錄製 "開始或接續錄製失敗", 共通 "儲存失敗", 照片 "照片無法讀取" 與 "移除失敗" |
| `UNREADABLE` | 路線檔案依 [§2.1.3](#sec-2-1-3) 無法讀取 | 檔案內容無法讀取 | 同 `NOT_FOUND`, 照片 "照片無法讀取" 除外 |
| `LOCKED` | 對接續錄製中的原檔改名, 刪除, 或改變它的照片 | 無法讀寫檔案 | 不發生, 畫面上對應的按鍵已停用 (PES §6.3, §9.8); 若發生同 `IO_ERROR` |
| `DUPLICATE_NAME` | 名稱與既有的路線重複 | - | 表 6-3 共通 "名稱重複" |
| `SOURCE_UNREADABLE` | 匯入的來源, 相簿或照片檔無法開啟, 讀取或解碼 | 無法讀取照片 | 匯入為表 6-3 匯入 "匯入失敗"; 檢視照片為照片 "照片無法讀取"; 搜尋照片為影片 "搜尋失敗"; 影片為影片 "製作失敗" |
| `FILE_TOO_LARGE` | 匯入的檔案超過 50 MB | - | 表 6-3 匯入 "匯入失敗" |
| `GPX_INVALID` | 不是有效的 GPX 檔 ([§4.4](#sec-4-4)) | - | 表 6-3 匯入 "匯入失敗" |
| `GPX_TOO_FEW_POINTS` | 點數不足 ([§4.4](#sec-4-4)) | - | 表 6-3 匯入 "匯入失敗" |
| `NO_ROAD_NEARBY` | 準心附近沒有可以移入的路網 | - | 表 6-3 規劃與量測中, 準心附近沒有步道或道路的訊息 |
| `ROUTE_NOT_FOUND` | 兩點之間沒有相連的路網 | - | 表 6-3 規劃與量測 "找不到路線" |
| `ROUTE_TOUGH_ONLY` | 不經過艱難路線即無法到達 | - | 表 6-3 規劃與量測 "會經過艱難路線" |
| `ROUTE_TIMEOUT` | 一段路線的計算超過 60 秒 | - | 表 6-3 規劃與量測 "計算時間過長" |
| `ROUTING_UNREADABLE` | 路網資料無法開啟或讀取 | - | 表 6-3 規劃與量測 "路網資料無法讀取" |
| `MAP_UNREADABLE` | 底圖或地圖樣式無法開啟或讀取 | 無法讀取地圖 | 地圖為表 6-3 地圖資料 "底圖或地圖樣式在使用中無法讀取"; 圖片為匯出 "匯出或分享失敗"; 影片為影片 "製作失敗" |
| `DEM_UNREADABLE` | 高程資料無法讀取 | - | 不顯示錯誤, 依 PES §7, §8, §10 顯示 "--" 或省略 |
| `TOO_LARGE`, `OUT_OF_MEMORY` | 存成圖片時圖片過大, 或繪製圖片與解碼照片時記憶體不足 | 記憶體不足 | 存成圖片為表 6-3 匯出 "匯出或分享失敗"; 影片為影片 "製作失敗"; 檢視照片為照片 "照片無法讀取" |
| `ENCODER_FAILED` | 硬體編碼器無法建立或編碼失敗 | 手機無法製作影片 | 表 6-3 影片 "製作失敗" |
| `INTERRUPTED` | 影片製作途中行程被結束 ([§2.11](#sec-2-11)) | 製作途中 Jiudge 被關閉 | 表 6-3 影片 "製作失敗", 於下次開啟 Jiudge 時 |
| `NET_UNREACHABLE` | 無法連線任一鏡像站 | - | 表 6-3 下載 "失敗的原因, 無法連線"; 地圖更新 "檢查失敗" |
| `HTTP_ERROR` | 網站回應錯誤的 HTTP 狀態碼 (全部鏡像站皆失敗) | - | 表 6-3 下載 "失敗的原因, 網站回應錯誤" |
| `NET_INTERRUPTED` | 下載途中連線中斷或逾時 | - | 表 6-3 下載 "失敗的原因, 下載中斷" |
| `FILE_CORRUPT` | 下載的大小與網站公告不符, 或解壓縮失敗 | - | 表 6-3 下載 "失敗的原因, 檔案損毀" |
| `STATS_FAILED` | 統計的計算發生例外 | 路線的內容無法計算 | 表 6-3 統計 "計算失敗" |

錄製服務的錯誤另依 PES 表 9-3 告知. `RecordingStatus.alerts` 的 `LOCATION_OFF`, `NO_FIX` 與 `WRITE_FAILED` 分別對應定位功能關閉, 定位訊號中斷與寫入失敗. 前兩者以 banner, 錄製通知與異常通知告知, 寫入失敗以對話框與異常通知告知 ([表 6-3](#tab-6-3)).

## <a id="sec-4-7"></a>4.7 例外的彙整

[表 4-10](#tab-4-10) 彙整 PES 規定的例外與錯誤, 供實作與測試時核對是否窮盡. 每列的行為以所列 PES 章節為準. 本文件一欄列出實現它的內部規則, 訊息的文字見[表 6-3](#tab-6-3).

> <a id="tab-4-10"></a><small>表 4-10. 例外的彙整</small>

| 情形 | 處理 | PES&nbsp;章&#8288;節&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 本&#8288;文&#8288;件&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; |
|:---|:---|:---|:---|
| 首次下載時空間不足 | 不開始下載, 顯示所需與剩餘的空間 | 3.2 | [§8.3](#sec-8-3) |
| 下載時無法連線, 網站錯誤, 中斷或檔案損毀 | 顯示原因與 "重試", 已下載的部分保留 | 3.2 | [§8.2](#sec-8-2), [§2.10](#sec-2-10) |
| 一個下載來源無法連線 | 改用下一個來源, 不顯示訊息 | 3.2 | [§8.2](#sec-8-2) |
| 下載途中 Jiudge 被結束 | 下次啟動顯示下載畫面, 開始下載即續傳 | 3.2 | [§2.10](#sec-2-10), [§7.1](#sec-7-1) |
| 地圖資料遺失或損毀 | 啟動時顯示下載畫面, 只下載缺少的項目 | 3.1 | [§2.4](#sec-2-4) |
| 底圖或地圖樣式在使用中無法讀取 | 以對話框告知, 地圖維持已繪出的部分; 下次啟動時只下載無法讀取的項目 | 3.1 | [§2.5](#sec-2-5), [§4.2.2](#sec-4-2-2) |
| 檢查地圖更新時無法連線或部分項目檢查失敗 | 顯示檢查失敗與 "重試" | 3.3 | [§8.4](#sec-8-4), [§4.1.1](#sec-4-1-1) |
| 地圖更新時空間不足 | "更新" 停用, 顯示所需與剩餘的空間 | 3.3 | [§8.3](#sec-8-3) |
| 地圖更新途中 Jiudge 被結束 | 已下載的部分保留, 再次更新時續傳 | 3.3 | [§2.10](#sec-2-10), [§3.4](#sec-3-4) |
| 地圖更新失敗或取消 | 已安裝的地圖資料不變, 失敗時告知原因 | 3.3 | [§4.1.1](#sec-4-1-1) |
| 地圖更新套用失敗 | 告知原因, 繼續使用原有的地圖資料, 可以再次套用 | 3.3 | [§4.2.1](#sec-4-2-1) |
| 權限被拒且系統不再詢問 | 說明用途並提供 "前往設定" | 2.3 | [§9.2](#sec-9-2) |
| 未授予所有檔案存取權 | 該操作不進行, 顯示訊息 | 2.3 | [§9.3](#sec-9-3) |
| 尚未授予位置權限或只授予概略位置 | 地圖上方以 banner 持續提示 | 4.2 | [§5.1](#sec-5-1), [§6.9](#sec-6-9) |
| 手機的定位功能已關閉 | 標記為位置過舊, 定位鍵開啟定位設定 | 4.2 | [§5.1](#sec-5-1), [§4.3.1](#sec-4-3-1) |
| 地點搜尋準備中或準備失敗 | 地圖上方以 banner 持續提示, 搜尋只能輸入座標 | 4.5 | [§4.2.6](#sec-4-2-6) |
| 查詢處沒有符號 | 顯示沒有可查詢的符號 | 4.6 | [§4.2.2](#sec-4-2-2) |
| 準心附近沒有路, 太接近最後一點, 找不到路線, 不經過艱難路線即無法到達, 計算時間過長 | 該次操作不生效, 顯示原因 | 5.1 | [§5.3](#sec-5-3) |
| 路網資料無法讀取 | 不能進入編輯或量測, 以對話框告知; 下次啟動時只下載路網資料 | 5.1 | [§5.3](#sec-5-3), [§2.5](#sec-2-5) |
| 放棄有未儲存變更的編輯 | 先確認 | 5.2 | [§6.9](#sec-6-9) |
| 規劃草稿無法讀取 | 刪除草稿, 進入地圖畫面時以限時訊息告知, 不顯示 "未儲存的規劃" 對話框 | 5.2 | [§2.3](#sec-2-3), [§6.5](#sec-6-5) |
| 草稿所編輯的既有規劃路線已不存在或無法讀取 | "繼續編輯" 照常, 儲存時成為新的規劃路線; "放棄" 只刪除草稿 | 5.2 | [§2.3](#sec-2-3) |
| Jiudge 在規劃路線的編輯中被結束 | 下次進入地圖畫面時詢問是否繼續編輯草稿 | 5.2 | [§2.3](#sec-2-3), [§6.5](#sec-6-5) |
| 名稱空白 | 確認名稱的按鍵停用 | 6.1 | [§4.2.7](#sec-4-2-7) |
| 名稱重複 | 名稱欄下方顯示名稱重複, 保留輸入 | 6.1 | [§4.2.7](#sec-4-2-7), [§6.7](#sec-6-7) |
| 儲存, 改名, 刪除或開啟失敗 | 告知原因, 資料維持原狀 | 5.2, 6.2, 6.3, 9.3 | [§4.2.7](#sec-4-2-7) |
| 路線子資料夾中有無法讀取的檔案 | 略過, 檔案管理畫面顯示數量 | 6.1 | [§2.1.3](#sec-2-1-3) |
| 接續錄製中的錄製軌跡 | 不能改名或刪除, 點選時顯示訊息 | 6.3 | [§4.2.7](#sec-4-2-7) |
| GPX 檔過大, 格式錯誤, 點數不足或無法讀取 | 告知原因, 不匯入 | 6.4 | [§4.4](#sec-4-4) |
| 編輯中由其他 App 收到 GPX 檔 | 不匯入, 顯示編輯中無法匯入 | 6.4 | [§6.4](#sec-6-4) |
| 量測或符號說明模式中收到 GPX 檔 | 結束該狀態後匯入 | 6.4 | [§6.4](#sec-6-4) |
| 下載畫面顯示時收到 GPX 檔 | 地圖資料下載完成並回到地圖畫面後匯入 | 6.4 | [§6.4](#sec-6-4), [§2.12](#sec-2-12) |
| GPX 檔的點沒有全部含時間, 或時間順序不正確 | 只能匯入為規劃路線, 對話框顯示原因 | 6.4 | [§4.4](#sec-4-4) |
| 沒有高程資料 | 坡度, 爬升, 海拔與剖面圖不顯示, 開啟坡度開關時顯示訊息 | 7, 8 | [§4.2.3](#sec-4-2-3), [§4.2.5](#sec-4-2-5) |
| 編輯中的點或本次錄製的點少於 2 點 | "統計" 或 "本次統計" 停用 | 8 | [§6.10](#sec-6-10) |
| 統計的對象為本次錄製或編輯中的規劃路線 | "存成圖片" 停用 | 11.6 | [§4.2.11](#sec-4-2-11) |
| 統計的對象為本次錄製, 編輯中的規劃路線或接續錄製中的錄製軌跡 | 剖面圖上地點的 "移除" 停用 | 8.4 | [§4.2.7](#sec-4-2-7), [§6.1](#sec-6-1) |
| 路線的總時間為零, 或高程資料無法讀取而不顯示剖面圖 | 橫軸的 "時間" 停用 | 8.3 | [§6.1](#sec-6-1) |
| 路線只有部分的點有時間 | 時間與速度只計算有時間的部分, 並告知 | 8.1 | [§5.2](#sec-5-2) |
| 匯入的路線時間順序不正確 | 不顯示時間與速度, 顯示原因 | 8.1 | [§5.2](#sec-5-2) |
| 統計計算失敗 | 告知原因, 關閉統計畫面 | 11.6 | [§4.2.5](#sec-4-2-5), [§6.1](#sec-6-1) |
| 座標卡查不到海拔 | 海拔顯示 "--" | 4.4 | [§6.9](#sec-6-9) |
| 已開啟的路線的檔案由其他程式刪除或搬移 | 回到 Jiudge 或開啟檔案管理畫面後移出地圖, 不顯示訊息. 正在檢視它的照片時回到地圖畫面 | 6.2 | [§2.8](#sec-2-8), [§4.2.7](#sec-4-2-7) |
| 使用者把檔案搬到另一個路線子資料夾 | 種類隨之改變, 資料不變 | 6.1 | [§3.1](#sec-3-1) |
| 地點搜尋尚在準備或準備失敗 | 剖面圖不標示地點, 影片不標示山頭 | 8.4, 10.4 | [§4.2.6](#sec-4-2-6) |
| 地點寫入檔案失敗 | 告知原因, 地點維持原狀 | 8.4 | [§6.1](#sec-6-1) |
| 開始錄製時權限不足 | 依權限決定不開始或照常開始 | 9.2 | [§9.1](#sec-9-1), [§9.2](#sec-9-2) |
| 錄製暫存檔無法建立, 或要接續的錄製軌跡無法讀取 | 告知失敗與原因, 錄製維持未錄製, 要接續的錄製軌跡不變 | 9.2 | [§4.1.2](#sec-4-1-2) |
| 繼續錄製時沒有精確定位或背景定位 | 先要求權限, 不授予時維持已暫停 | 9.3 | [§4.1.2](#sec-4-1-2), [§4.3.2](#sec-4-3-2) |
| 本次錄製的點少於 2 點 | 結束錄製時 "儲存" 停用, 並說明原因 | 9.3 | [§6.7](#sec-6-7) |
| Jiudge 在錄製期間被結束或手機關機 | 已寫入的點, 已加入的照片與描述保留, 下次啟動轉為已暫停, 進入地圖畫面時詢問處置. 定位權限已被收回時亦同 | 9.4 | [§2.2](#sec-2-2), [§7.3](#sec-7-3) |
| 未儲存的錄製無法讀取 | 進入地圖畫面時以限時訊息告知, 不顯示 "未儲存的錄製" 對話框, 錄製為未錄製 | 9.4 | [§2.2](#sec-2-2) |
| 錄製中定位功能關閉或定位訊號中斷 | 地圖上方以 banner 持續提示, 錄製通知與異常通知同時告知 | 9.5 | [§5.1](#sec-5-1), [§4.3.5](#sec-4-3-5) |
| 錄製中點或照片的紀錄寫入失敗 | 轉為已暫停, 告知原因並發出異常通知 | 9.5 | [§2.2](#sec-2-2), [§7.3](#sec-7-3) |
| 錄製期間通知未授予 | 地圖上方以 banner 持續提示 | 9.5 | [§9.1](#sec-9-1) |
| 照片不在手機上, 或在相簿中被改名 | 路線上不顯示該照片, 照片標記與張數隨之減少, 不另行告知. 紀錄與描述保留, 照片回到手機上或還原到有該照片的手機時再次顯示 | 9.8 | [§5.4.3](#sec-5-4-3) |
| 照片在相簿中被搬到其他資料夾 | 路線照常顯示該照片 | 9.8 | [§5.4.3](#sec-5-4-3) |
| 照片無法讀取 | 照片檢視畫面顯示原因, "製作影片" 對話框不列出該照片 | 10.4, 11.7 | [§5.4.4](#sec-5-4-4) |
| 描述無法寫入, 或照片移除失敗 | 告知原因, 描述與照片維持原狀, 錄製的狀態不變 | 9.8 | [§5.4.5](#sec-5-4-5), [§4.2.12](#sec-4-2-12) |
| 接續錄製期間檢視原錄製軌跡的照片 | "從軌跡移除" 與 "編輯描述" 停用 | 9.8 | [§5.4.4](#sec-5-4-4) |
| 匯出時同名檔案已存在 | 詢問使用者取代, 自動編號, 重新命名或取消 | 10 | [§3.2](#sec-3-2), [§4.2.11](#sec-4-2-11) |
| 手機沒有可以開啟資料夾的程式 | 以限時訊息告知無法開啟, 並列出檔案的位置 | 10 | [§4.3.1](#sec-4-3-1) |
| 匯出, 分享或影片製作失敗 | 告知原因, 不留下不完整的檔案. 分享失敗時不開啟分享選單. 影片製作失敗時另發出通知 | 10, 10.2, 10.4 | [§3.3](#sec-3-3), [§4.1.3](#sec-4-1-3), [§4.3.3](#sec-4-3-3) |
| 製作影片的錄製軌跡沒有照片 | 顯示時間與速度, 且不是接續錄製中的原檔時, 先詢問是否搜尋照片; 其餘情形只供設定影片的長度 | 10.4 | [§5.4.6](#sec-5-4-6) |
| 選擇製作影片或搜尋時相簿無法讀取, 沒有找到照片, 或照片無法存入錄製軌跡 | 告知失敗的原因或沒有找到, "製作影片" 對話框只供設定影片的長度 | 10.4 | [§5.4.6](#sec-5-4-6) |
| 搜尋照片途中 Jiudge 被結束 | 錄製軌跡維持搜尋前的內容 | 10.4 | [§5.4.6](#sec-5-4-6) |
| 製作影片的錄製軌跡的照片全部無法讀取 | 不詢問, "製作影片" 對話框只供設定影片的長度 | 10.4 | [§5.4.6](#sec-5-4-6) |
| 製作影片時沒有選取任何照片 | 照常製作, 影片不含照片 | 10.4 | [§4.1.3](#sec-4-1-3) |
| 建立影片的快照時, 選取的照片已不在手機上或無法讀取 | 影片略過該張照片 | 10.4 | [§4.1.3](#sec-4-1-3) |
| 影片製作中選擇製作另一部 | "製作影片" 停用 | 10.4 | [§4.1.3](#sec-4-1-3) |
| 影片製作途中 Jiudge 被結束 | 製作失敗, 下次開啟 Jiudge 時告知, 須重新製作 | 10.4 | [§2.11](#sec-2-11), [§6.5](#sec-6-5) |

# <a id="sec-5"></a>5. 核心邏輯與參數

PES 與 UX 規格書規定使用者得到的結果與外觀的意義, 本章規定達成這些結果的規則, 門檻, 時間與尺寸. 依使用經驗調整這些數值而不改變 PES 規定的結果時, 只修改本文件. 各節依功能排列, 依序為定位與點的寫入 ([§5.1](#sec-5-1)), 海拔, 坡度與統計 ([§5.2](#sec-5-2)), 路線計算與規劃的編輯 ([§5.3](#sec-5-3)), 照片 ([§5.4](#sec-5-4)), 地點索引, 搜尋與剖面圖上的地點 ([§5.5](#sec-5-5)), 符號說明 ([§5.6](#sec-5-6)), 座標 ([§5.7](#sec-5-7)), 比例尺與畫面距離 ([§5.8](#sec-5-8)), 路線的畫法 ([§5.9](#sec-5-9)), 剖面圖 ([§5.10](#sec-5-10)), 圖片 ([§5.11](#sec-5-11)), 影片 ([§5.12](#sec-5-12)), 名稱的預填 ([§5.13](#sec-5-13)) 動畫, 地圖的移動與框住路線 ([§5.14](#sec-5-14)), 以及日期, 時刻, 數字與版本的寫法 ([§5.15](#sec-5-15)).

## <a id="sec-5-1"></a>5.1 定位與點的寫入

`GpsSource` 依下列規則取得定位:

- 訂閱 `LocationManager` 的 `gps` 與 `network` 兩個來源, 間隔 1000 ms, 最小距離 0 m. 另訂閱 `GnssStatus` 取得衛星數與訊號強度.
- 一個定位來自 `gps` 時為衛星定位, 來自 `network` 時為網路定位. 地圖的現在位置 (`fix`) 採用最近的定位, 但最近 30 秒內有衛星定位時, 網路定位不取代它. 衛星定位一律取代網路定位, 即使它產生的時刻較早. 30 秒與[表 5-1](#tab-5-1) 的來源規則相同, 使地圖顯示的來源與錄製寫入的來源一致.
- 最近 10 秒內沒有收到定位時, `fixStale` 為 `true`, 現在位置標記為位置過舊 (PES 表 4-1). 尚無定位時同樣為 `true`. 上述的時間以定位產生時的單調時鐘計算, 不受手機的時刻被調整影響.
- 不採用系統保存的上一次位置 (`getLastKnownLocation`), 收到第一個定位之前沒有現在位置. 它可能是數小時前或很遠的位置.
- 只允許概略位置時, 只訂閱 `network`.
- 手機的定位功能開關以 `LocationManager.isLocationEnabled` 判定, 並接收 `LocationManager.PROVIDERS_CHANGED_ACTION` 的廣播即時更新.
- 定位資訊對話框的訊號評等, 以使用中衛星的平均載波雜訊比計算, 達 35 dB-Hz 為良好, 達 25 dB-Hz 為普通, 其餘為微弱 (PES §4.2).

`HeadingProvider` 以旋轉向量感測器 (`TYPE_ROTATION_VECTOR`) 取得手機的朝向, 取樣頻率為 `SENSOR_DELAY_UI`, 以係數 0.15 做指數平滑 (每次取新值的 15%), 並依地磁偏角換算為真北方位. 地磁偏角依最近的定位計算, 尚無定位時不換算. 朝向指畫面上緣所指的方向, 因此另依畫面的旋轉加上 0, 90, 180 或 270 度. 朝向的誤差取感測器提供的估計值, 沒有時依精度的等級取 15, 30, 45 或 55 度, 同樣以係數 0.15 平滑. 手機沒有該感測器時 `hasCompass` 為 `false`. 行進方向取自定位的方向 (`bearing`), 只在定位回報的速度達每秒 0.5 m 時採用, 低於此速度視為靜止 (PES §4.2, 表 4-4).

錄製服務的 `FixGate` 依[表 5-1](#tab-5-1) 判定點的寫入, 以達成 PES 表 9-2 規定的結果. 每個錄製區段開始時, `RecordingStatus.isLocating` 為 `true`, 該區段寫入點或錄製暫停時改為 `false`. 錄製軌跡已有先前的點時 (繼續錄製或接續錄製), 收到符合[表 5-1](#tab-5-1) 精度規則的定位時亦改為 `false`, 因為使用者停留在上一點的位置時不寫入點.

> <a id="tab-5-1"></a><small>表 5-1. 點的寫入規則</small>

| 規&#8288;則&numsp;&numsp; | 內容 |
|:---|:---|
| 精度 | 衛星定位的水平精度須在 30 m 以內. 網路定位的水平精度須在 100 m 以內 |
| 來源 | 網路定位只在最近 30 秒沒有衛星定位時才寫入. 衛星定位恢復時立即改回衛星定位 |
| 間距 | 與上一個寫入點的距離須達該定位的水平精度, 且至少 5 m. 衛星定位的間距要求最多為 30 m, 網路定位最多為 100 m |
| 跳點 | 由上一個寫入點移到該定位所需的速度超過每秒 10 m, 且超過定位回報速度的 3 倍時, 該定位暫不寫入. 下一個定位相對於該定位同樣不超過上述速度時, 該定位與下一個定位依序寫入; 否則該定位捨棄 |
| 第一點 | 衛星定位的精度達 30 m 以內時寫入第一點. 精度未達時, Jiudge 以收到的定位中精度最佳且在 100 m 以內者 (衛星定位或網路定位) 為暫定起點. 現在位置與暫定起點的距離超過兩者精度的較大者, 且至少 5 m 時, 視為使用者開始移動, Jiudge 寫入暫定起點為第一點. 精度一直未達時, Jiudge 持續等待, 不設時限 |

點的寫入另依下列規則:

- 沒有水平精度值的定位視為符合精度的規則, 間距的要求以 5 m 計算. 少數手機的定位不帶精度值, 拒絕這些定位會使錄製寫不進任何點.
- 跳點的判定中, 定位回報的速度不存在時, 只以每秒 10 m 判定.
- 間距先於跳點判定, 未達間距的定位直接捨棄. 精度不足的定位不用於證實暫緩的定位, 後者繼續等待.
- 時刻不晚於上一個寫入點的定位, 視為跳點而等待下一個定位證實. 接續的錄製軌跡可能為匯入的檔案, 最後一點的時刻可能在未來, 直接捨棄會使錄製寫不進任何點.
- 精度相同時, 較新的定位取代暫定起點. 沒有精度值的定位排在有精度值者之後.
- 寫入的點以 `pt.src` 記錄來源 ([§2.1.2](#sec-2-1-2)).
- 錄製暫停後繼續, 或恢復後繼續時, `FixGate` 的狀態 (上一個寫入點, 暫緩的跳點) 以錄製暫存檔中最後一個 `pt` 為上一個寫入點重新開始, 並且不再經過第一點的判定. 該點沒有 `t` 時, 它的時刻視為 0, 使移動的速度必定合理, 新的點只受間距與精度的規則限制.

錄製中的異常依下列規則判定 (PES 表 9-3):

- 定位訊號中斷只在錄製中判定. 時間以收到定位當下的單調時鐘計算, 因為衛星的時刻與手機的時鐘可能相差很多. 自最後一次收到任何定位 (或開始, 繼續錄製) 起計時, 連續 5 分鐘沒有定位時開始, 收到定位時結束. 轉為已暫停時停止計時, 進行中的異常隨之結束; 繼續錄製時重新計時. banner 與通知中的分鐘數每分鐘更新一次.
- 定位功能關閉只在錄製中判定, 以 `GpsSource.serviceEnabled` 為 `false` 開始, 為 `true` 或轉為已暫停時結束. 繼續錄製時定位功能仍關閉者, 為新的一次異常.
- 寫入失敗, 以點, `end`, `sec` 或照片的紀錄附加或同步失敗開始 ([§2.2](#sec-2-2)), 描述與移除的附加失敗, 以及已暫停時照片的紀錄附加失敗除外 ([表 7-2](#tab-7-2)), 以繼續錄製成功或結束錄製結束.
- 一次異常自開始至結束為**同一次異常**, 期間只發出一則異常通知. 結束後再次開始, 即為新的一次.

## <a id="sec-5-2"></a>5.2 海拔, 坡度與統計

`DemElevation` 依下列規則查詢海拔:

- 高程資料為 1 度 x 1 度的 `.hgt` 檔, 每個檔案為邊長 3601 或 1201 點的方格 (由檔案大小判定). 查詢點所在的 4 個格點以雙線性內插求海拔.
- 格點的值為 -32768 (無資料) 時, 以其餘有效格點中距查詢點最近者的值代替. 4 個格點皆無資料時, 該點為涵蓋範圍外.
- 地圖資料清單沒有查詢點所在的 1 度方格的 `.hgt` 檔時為涵蓋範圍外; 清單列有而檔案不存在, 大小不符或無法開啟時為無法讀取.
- 檔案以記憶體映射開啟, 最多同時保留 8 個, 超過時關閉最久未使用者.

坡度與爬升依下列規則計算, 地圖, 規劃, 量測, 錄製, 統計, 圖片與影片皆適用 (AD-10):

- 每個不相連的部分各自沿線每 30 m 取一個取樣點, 第一個在部分的起點; 部分的終點與最後一個取樣點不重合時, 終點另為一個取樣點.
- 取樣點的坡度以前後兩個取樣點的海拔差與距離計算 (部分的兩端以自己與相鄰的一點計算), 單位為度, 上坡為正. 分級依[表 5-2](#tab-5-2). 前後的取樣點沒有海拔時, 以最近一個有海拔的取樣點的值代替; 部分全部沒有海拔時, 不計算坡度.
- 每個取樣點的坡度分級涵蓋其前後各 15 m, 相鄰同級者合為一段. 剖面圖的曲線依此分段著色. 地圖的坡度色依 [§5.9](#sec-5-9) 另合併過短的分段.
- 累計爬升, 累計下降, 上坡與下坡里程以同一組取樣點計算. 每個部分以其第一個取樣點為基準點, 之後依序比較每個取樣點與基準點的海拔差. 差達 10 m 以上時, 差值計入累計爬升, 兩點之間的距離計入上坡里程, 該取樣點成為新的基準點. 差達 -10 m 以下時, 差值的絕對值計入累計下降, 兩點之間的距離計入下坡里程, 該取樣點成為新的基準點. 差在兩者之間時不計入, 基準點不變. 沒有海拔的取樣點不參與比較. 這項規則濾除細小的起伏 (PES §8.1).
- 統計的移動時間, 以相鄰兩個有時間的點的平均速度達每秒 0.3 m 判定 (PES 表 8-1); 兩點分屬不同部分時不計入. 最高速率為同一部分中相鄰兩個有時間的點的平均速度的最大值, 時間差為零的兩點不參與計算.
- 最高海拔與最低海拔取全部取樣點的海拔的最大值與最小值.
- 時間與速度依內容計算, 與種類無關 (PES §8.1). 每個部分只計第一個至最後一個帶 `t` 的點, 平均速率與移動均速的距離也只取這個範圍. 一個部分結束的時刻, 在其最後一點有 `t` 且該部分有 `end` 時為 `end` 的時刻, 其餘情形為最後一個帶 `t` 的點的時刻. 總時間為各部分自第一個帶 `t` 的點至結束的時刻的總和, 部分與部分之間不計入 (PES 表 8-1). 範圍之外的取樣點沒有時刻.
- 計算之前以 `TimeRecord` 判定時間的完整程度. 全部的點皆沒有 `t` 時為 `NONE`. `origin` 為 `import` 而時刻依點的順序有減少時為 `REVERSED`, 其餘情形中只有部分的點有 `t` 時為 `PARTIAL`. `NONE` 與 `REVERSED` 不計算時間與速度. 本次錄製的 `origin` 沿用原檔的值.

坡度的分級如[表 5-2](#tab-5-2), 分級的名稱與順序依 PES 表 7-2.

> <a id="tab-5-2"></a><small>表 5-2. 坡度分級的界線</small>

| 分級 | 坡度 (度) |
|---|---|
| 陡上坡 | 16 以上 |
| 上坡 | 4 以上, 未滿 16 |
| 平緩 | 大於 -4, 未滿 4 |
| 下坡 | 大於 -16, -4 以下 |
| 陡下坡 | -16 以下 |

以時間為橫軸的剖面圖另使用有時間的點. `TraceStatsCalculator` 在 `Profile.recorded` 中列出各部分每個有時間的點的沿線距離與經過時間.

錄製服務在每寫入一點後更新錄製的資訊. 距離與累計爬升只對新增的部分續算, 取樣點與基準點延續先前的計算, 結果與整條重新計算相同. 規劃與量測在每次加入或取消點後, 以整條路線重新計算; 重新計算完成前維持原值, 計算失敗時爬升與下降顯示 "--".

## <a id="sec-5-3"></a>5.3 路線計算與規劃的編輯

`RouteCalculator` 依下列規則呼叫 BRouter:

- 設定檔有兩個, 皆隨 App 安裝, 並以距離最短者為路線. `hiking-mountain-tough.brf` 視艱難路線與其他路相同, 用於把點移到路網上, 以及一段路線的第一次計算. `hiking-mountain.brf` 完全排除艱難路線. 兩者皆使沒有 `highway` 標籤的線條不能通行, 因此不經過渡輪.
- BRouter 在設定檔所在的資料夾讀取 `lookups.dat`, 因此設定檔與 `lookups.dat` 放在同一個固定資料夾 `{app}/routing-profiles/` ([§3.4](#sec-3-4)). 設定檔由 `ProcessStartup` 每次行程啟動時複製 ([§7.1](#sec-7-1)); `lookups.dat` 由 `RouteCalculator` 在依清單開啟路網資料時, 與路網資料的版本資料夾中的 `lookups.dat` 大小不同或不存在者, 先複製過去. 未採用把設定檔放進路網資料的版本資料夾, 因為版本資料夾會隨地圖更新刪除.
- 艱難路線 (PES §5.1) 指 `trail_visibility` 為 `bad`, `horrible` 或 `no`, 或 `sac_scale` 為 `demanding_alpine_hiking` 或 `difficult_alpine_hiking` 的路段. 判定以計算結果所帶的各路段標籤進行, 不讀取底圖. BRouter 的結果只含設定檔提及的標籤, 因此 `hiking-mountain-tough.brf` 雖不改變艱難路線的權重, 仍須提及這兩個標籤. 標籤無從得知的部分視為艱難路線, 使路線不致在使用者不知情時經過它.
- 每段的時限為 60 秒, 該段的各次計算共用. 每次計算以剩餘的時間設定 BRouter 的 `maxRunningTime`, 沒有剩餘的時間時不再計算. 超過時為 `ROUTE_TIMEOUT`.
- 路網資料不存在, 大小不符, 或以它建立計算引擎失敗時為 `ROUTING_UNREADABLE`, 並記錄 `routing`. 設定檔或 `lookups.dat` 的複本缺少時只回傳 `ROUTING_UNREADABLE`, 不記錄, 因為路網資料本身沒有損壞.
- 一次計算沒有錯誤訊息且產生路線時為成功. 其餘情形依下列順序判定:
    1. BRouter 指出缺少某個路網資料檔, 而該檔列於地圖資料清單時為 `ROUTING_UNREADABLE`; 未列於清單 (涵蓋範圍外) 時為 `NO_ROAD_NEARBY`.
    2. 錯誤訊息為 BRouter 表示資料無法讀取的訊息 (`segment directory `, `error reading datafile `, `file of size `, `checksum error`, `checkum error`, `old, unsupported data-format`, `lookup version mismatch`) 時為 `ROUTING_UNREADABLE`.
    3. 耗時達到該次計算的時限時為 `ROUTE_TIMEOUT`.
    4. 訊息含 `position not mapped in existing datafile` 時為 `NO_ROAD_NEARBY`.
    5. 其餘為 `ROUTE_NOT_FOUND`.
- 座標以 BRouter 的整數格式 (度 x 1,000,000 加上偏移) 傳入.

一段路線依下列步驟計算, 使它只經過使用者指定的艱難路線 (PES §5.1):

1. 以 `hiking-mountain-tough.brf` 計算兩點之間最短的路線. 沒有經過艱難路線時即為結果.
2. 端點所在的路段為艱難路線, 且距端點 12 m 以內沒有其他的步道或道路時, 該端點視為加在艱難路線上, 由該端點起連續的艱難路線保留. 是否有其他的路, 以 `hiking-mountain.brf` 計算該端點到其東方 1 m 之處的一段判定. 起點移動超過 12 m, 或沒有路線時, 即為沒有其他的路.
3. 兩端保留的部分之外沒有艱難路線時, 第一次計算的路線即為結果.
4. 其餘部分以 `hiking-mountain.brf` 重新計算, 與保留的部分相接. 重新計算的任一端移動超過 12 m, 或沒有路線時, 為 `ROUTE_TOUGH_ONLY`. BRouter 在附近沒有相通的路時會把端點移到遠處的路, 因此須判定移動的距離.

準心附近沒有路的判定如下. BRouter 會把航點移到路網上, 離路遠時可能移到距離較遠的道路, 因此由 Jiudge 自行判定. 新的點移入路網後的位置 (第一次計算的結果的第一點或最後一點) 與使用者放置之處的地面距離, 大於 48 dp 換算的地面距離 ([§5.8](#sec-5-8)) 時, 為 `NO_ROAD_NEARBY`. 48 dp 與地圖上標記的點選範圍相同 (UX §4.10). 規劃或量測的第一點沒有相鄰的點, `RouteCalculator.snap` 以該點及其東方 1 m 之處為兩端計算一段, 以結果的第一點為移入後的位置.

規劃路線的編輯與量測以各部分的點 (`TrackSection`) 為內容, 路段的分界見 [§2.1.2](#sec-2-1-2). 依下列規則改變 (PES §5.1):

- "加入一點" 在最後一個部分之後附加, 計算最後一點到新點的一段, 新點標 `plan`, 路線計算得出的中間各點沒有 `wpt`, 規劃的點皆沒有 `t`. 在沒有任何點的路線上放下的第一點同樣標 `plan`. 準心位於已有的點或路線上時同樣如此.
- 新的點與最後一點的地面距離在 5 m 以內時不加入, 並告知太接近 (PES §5.1).
- 與已確定的點相連的一段, 先把該點移到最近的路網再計算, 移入前後的兩個位置之間以直線連接, 直線的長度計入距離. 兩個位置相距 0.5 m 以內時視為同一處.
- 新的點附近有路網, 但與另一端不相連時為 `ROUTE_NOT_FOUND`. 相連而須經過使用者沒有指定的艱難路線時為 `ROUTE_TOUGH_ONLY`.
- "取消一點" 移除最後一個標 `plan` 的點與通往它的路段. 規劃路線另有其他不相連的部分, 而該部分移除後只剩一點時, 該點一併移除. 最後一段為不能移除的路段時停用.
- 每次操作的全部計算成功後, 才更新點與路段並寫入規劃草稿. 計算中只允許一個操作, 按返回鍵即取消計算, 點與路段維持操作前的狀態.
- 編輯中路網資料無法讀取時, 已有點者留在編輯, 沒有任何點者離開編輯, 皆顯示對話框.

## <a id="sec-5-4"></a>5.4 照片

路線上的照片留在相簿, Jiudge 只保存照片的紀錄與描述 (AD-19). 本節依序規定相機照片的判定與拍攝時刻 ([§5.4.1](#sec-5-4-1)), 錄製中的加入 ([§5.4.2](#sec-5-4-2)), 在相簿中的尋找與在路線上的位置 ([§5.4.3](#sec-5-4-3)), 標記與檢視 ([§5.4.4](#sec-5-4-4)), 描述 ([§5.4.5](#sec-5-4-5)), 製作影片前的搜尋 ([§5.4.6](#sec-5-4-6)), 以及實作時須成立的條件 ([§5.4.7](#sec-5-4-7)).

### <a id="sec-5-4-1"></a>5.4.1 相機照片的判定與拍攝時刻

錄製中的加入與製作影片前的搜尋使用同一判定 (AD-20). 照片由相機拍攝, 指符合下列其中一項:

- 查得存入照片的 App, 且該 App 為相機 App ([§4.3.4](#sec-4-3-4)), 不論照片位於哪一個資料夾. 各廠牌的相機存放照片的資料夾不同, 因此不以資料夾判定.
- 查不到存入照片的 App (Android 9 以下, 或 `OWNER_PACKAGE_NAME` 為 `null`, 例如自另一支手機複製而來), 而照片位於儲存空間根目錄的 `DCIM/` 之下 (不分大小寫, 含記憶卡), 且 EXIF 的 `Make` 與 `Model` 皆不為空白.

拍攝時刻依序取下列各項中第一個有值者. 加入, 尋找與搜尋皆以同一個函數取得, 使同一張照片前後得到同一個值:

1. `DATE_TAKEN`.
2. EXIF 的 `DateTimeOriginal` 與 `OffsetTimeOriginal`, 沒有時區時視為手機目前的時區.
3. `DATE_ADDED`, 即存入相簿的時刻.

EXIF 以 Android 平台的 `android.media.ExifInterface` 讀取, 只在上述規則需要時讀取.

### <a id="sec-5-4-2"></a>5.4.2 錄製中的加入

`PhotoWatcher` 依下列規則加入照片 (PES §9.8). 加入只在路線的內容中新增照片的紀錄, 不讀取照片的像素, 也不寫入任何照片檔:

- 開始錄製時記下相簿中照片最大的 `_ID`, 之後只處理 `_ID` 較大者. 恢復錄製時以恢復當下的最大值重新記下, 因為恢復之前沒有錄製中的期間. 無法查詢時以 0 代替, 這時只依拍攝時刻排除先前的照片.
- 查詢的時機有三, 即相簿改變的通知 ([§4.3.4](#sec-4-3-4)), 主 Activity 進入 `onStart`, 以及使用者按 "儲存". 後兩者使通知被系統合併或延遲時, 照片仍會加入 (PES §9.8). 查詢中再收到要求時, 結束後再查詢一次.
- 照片由相機拍攝, 且拍攝時刻落在本行程中錄製中的期間 (開始或繼續錄製, 至暫停或結束) 之內才加入. 比較時, 期間的開始時刻捨去不足一秒的部分, 因為部分相機記錄的拍攝時刻只到秒.
- 已加入與判定不加入的照片, 以 `_ID` 記住而不重複處理, 使用者移除的照片因此不再加入. 判定所需的 EXIF 無法讀取時, 該次不加入也不記住, 於下次查詢時再判定, 因為檔案可能尚未寫完.
- 檔名與拍攝時刻和既有的紀錄相同者不重複加入.
- 使用者按 "儲存" 時, 等待查得的照片加入後, 再進行 [§2.2](#sec-2-2) 的儲存. 存入的 App 尚在寫入的照片不等待. 儲存失敗而錄製的狀態不變時, 監看照常繼續.

### <a id="sec-5-4-3"></a>5.4.3 在相簿中的尋找與在路線上的位置

`PhotoAlbum.find` 以檔名與拍攝時刻尋找照片, 兩者與紀錄的 `file` 及 `t` 完全相同才視為同一張, 不限相簿中的資料夾 (AD-19). 檔名的比對區分大小寫. 尋找依下列步驟進行:

1. 以 `DISPLAY_NAME IN (...)` 查詢, 每次至多 200 個檔名, 並排除 [§4.3.4](#sec-4-3-4) 所列的照片. 每個檔名為一個查詢參數, 而 SQLite 3.32.0 之前每個查詢的參數上限預設為 999 ([SQLite 的限制](https://www.sqlite.org/limits.html)), Android 11 以下內含的 SQLite 早於 3.32 ([Android 各版本的 SQLite](https://developer.android.com/reference/android/database/sqlite/package-summary)). 200 低於這個上限, 並為其他條件的參數留有餘裕.
2. 對查得的每一筆依 [§5.4.1](#sec-5-4-1) 取得拍攝時刻, 與紀錄比對. 所需的 EXIF 無法讀取時視為不相符.
3. 相符者超過一筆時, 取 `DATE_ADDED` 最小者, 相同時取 `_ID` 最小者, 即最早存入相簿的一張.

`PhotoLookup` 在下列時機尋找, 結果保存於記憶體, 不寫入任何檔案:

- 路線開啟, 重新讀取或移出地圖時, 以及本次錄製的照片的紀錄改變時, 只處理有變動的路線.
- 主 Activity 進入 `onStart` 時, 取得檔案存取權時, 以及主 Activity 可見期間收到相簿改變的通知時, 重新尋找全部的照片. 取得檔案存取權另列一項, 因為 Android 10 以下以對話框授予, 主 Activity 不重新進入 `onStart`. 尋找中再收到通知時, 結束後再尋找一次.

照片被刪除時, 標記與張數因此於使用者回到 Jiudge 時減少; 照片回到手機, 或在相簿中被搬到其他資料夾後, 重新尋找即再次找到 (PES §9.8). 每次尋找皆重新查詢, 因此不論 `_ID` 是否改變, 結果皆相同. 找不到的照片只是不顯示, 紀錄不變 ([§2.1.2](#sec-2-1-2)). `ExportCoordinator` 與 `VideoSnapshot` 在使用照片時各自呼叫 `find`, 不使用 `PhotoLookup` 的結果, 因為對象不一定是已開啟的路線.

照片在路線上的位置由拍攝時刻與路線的點推算, 不存入路線檔案. 已開啟的路線由 `PhotoLookup` 在尋找時計算. 本次錄製由 `RecordingSession` 計算, 經 `RecordingStatus.photos` 提供 (AD-7), `PhotoLookup` 不另行計算. 兩者使用同一個函數 `photoPosition`, 規則如下:

- 只以帶 `t` 的 `pt` 推算. 拍攝時刻落在同一部分中兩個帶 `t` 的點之間時, 依時間的比例取兩點之間的位置; 兩者之間有沒有 `t` 的點時, 沿這些點的折線內插.
- 拍攝時刻晚於一個部分最後一個帶 `t` 的點, 且早於下一部分第一個帶 `t` 的點時, 取前者. 停留之後才暫停時拍攝的照片因此位於停留之處.
- 拍攝時刻早於第一個帶 `t` 的點時取該點, 晚於全部帶 `t` 的點時取其中最後一點. 錄製中取最後寫入的點者, 於下一點寫入後重新推算.
- 全部的點皆沒有 `t` 時取第一點. 路線沒有任何點時沒有位置, 照片在第一點寫入後才出現.

### <a id="sec-5-4-4"></a>5.4.4 標記, 檢視與解碼

照片的顯示依下列規則 (PES §9.8):

- 路線卡與錄製面板的照片張數, 為在相簿中找到的照片數. 張數為 0 時不列出該項. 照片開關在已開啟的路線與本次錄製的張數合計為 0 時不顯示.
- 同一條路線的照片依拍攝時刻逐張歸入標記. 照片與某個標記在畫面的水平與垂直方向皆相距不足 46 dp 時歸入該標記, 有數個符合時取水平差與垂直差中較大者最小的標記; 沒有符合者時另立一個標記, 位於該張照片的位置. 46 dp 為標記的外緣邊長 44 dp 加 2 dp 的間隔. 地圖的縮放或旋轉改變時重新計算.
- 照片標記的合一, 縮圖與點選由 `PhotoMarkers` 處理. 縮圖以 `PhotoReader.thumbnail` 在背景讀取, 同時至多 2 張, `px` 為 36 dp 換算的像素, 只在照片開關開啟時讀取. 縮圖以 `_ID` 與 `DATE_MODIFIED` 為鍵保存於記憶體, 照片被改寫時因此重新讀取, 無法讀取者不重試, 照片移除, 找不到或路線移出地圖時捨棄.
- "製作影片" 對話框的縮圖由 `FileManagerState` 經 `PhotoReader.thumbnail` 在背景讀取, 同時至多 2 張, `px` 為縮圖的邊長 (格寬) 換算的像素. 只讀取畫面上看得到的照片, 對話框關閉時捨棄.
- 點選照片標記時, 照片檢視畫面只列出該標記的 `PhotoGroup.photos`, 從第一張開始. 檢視期間不因地圖的縮放或新加入的照片而增加. 只有一張時不顯示張數.
- 檢視期間在相簿中找不到的照片自檢視的清單移除, 之後顯示的照片與使用者移除照片時相同 (PES §11.7). 照片仍在相簿中而無法讀取時, 照片的位置顯示原因, 即 [§4.6](#sec-4-6) 中對應代碼的原因文字.
- 照片檢視畫面以雙指縮放, 最大為 5 倍, 切換照片後恢復為 1 倍. 頁面靜止時才接受縮放, 使滑動切換與縮放不同時發生.
- 移除照片後, 該照片自檢視的清單刪除, 改為顯示下一張, 移除的是最後一張時顯示前一張. 清單為空時關閉照片檢視畫面.
- 移除或編輯描述完成後, 已開啟的路線依 [§4.2.7](#sec-4-2-7) 的規則重新讀取, 本次錄製由 `RecordingStatus.photos` 更新, 標記, 張數與描述隨之改變.
- 移除照片與儲存描述不同時進行, 因為兩者共用 `RecordingStatus.photoEdit`. 移除期間兩個按鍵停用.
- 描述以路線目前的內容顯示, 不等待相簿重新尋找, 使儲存後立即顯示新的描述.
- 接續錄製期間, 來自原檔的照片 (`fromSource` 為 `true`) 不能移除, 也不能編輯描述, 兩個按鍵停用.

`PhotoReader` 直接讀取相簿中的照片檔. 影片快照中的照片檔為原檔的複製, 同樣帶有 EXIF 方向, 由 `VideoOverlay` 以 `PhotoReader` 的函數讀取. 兩者皆依下列規則解碼:

- 先只讀取尺寸, 再以 2 的次方取樣解碼, 以控制記憶體用量. 取樣後, 照片檢視畫面的長邊不低於畫面的長邊, 縮圖的短邊不低於 `px`, 影片依 [§5.12.1](#sec-5-12-1). 照片原本較小時不放大.
- 依 EXIF 的 `Orientation` 旋轉與翻轉像素, 使照片正立. 沒有這個欄位, 或 EXIF 無法讀取時不旋轉.

### <a id="sec-5-4-5"></a>5.4.5 照片的描述

描述存於路線檔案的 `photo.desc` ([§2.1.2](#sec-2-1-2)), 不讀取也不寫入照片檔內的描述欄位 (AD-19). 描述的文字依下列規則 (PES §9.8, MRS F35):

- 長度上限為 60 字, 與名稱相同, 以字素叢集計算 ([§4.2.7](#sec-4-2-7)). 60 字即使全為全形字, 在影片中也能以三行完整顯示, 三行的高度不使直式 3:4 的照片縮小 ([§5.12.1](#sec-5-12-1)).
- 不含換行. 每個換行在影片中多佔一行, 會使較短的描述也超過三行. 鍵盤的完成鍵等同 "儲存", 貼上的文字中的換行換為空白.
- 儲存時去除前後的空白, 去除後為空字串時即為沒有描述.
- 輸入欄拒絕第 61 字之後的輸入, 貼上的文字超過時截斷至 60 字. 輸入法組字期間不套用上限, 組字完成時才截短新輸入的部分. 組字中按 "儲存" 時, 先截短再儲存.
- 已存的描述超過 60 字時 ([§2.1.2](#sec-2-1-2)), 輸入欄照原樣顯示, 接受不增加字數的修改, 不自動截短, 使只修改其中幾個字時不遺失其餘的內容.

`PhotoDescriptionEditor` 依下列流程寫入:

1. 使用者按 "編輯描述" 時開啟 "照片描述" 對話框, 輸入欄預填目前的描述, 游標位於末尾.
2. 使用者按 "儲存" 時, 內容與原本相同者直接關閉對話框. 其餘情形, 已儲存的路線呼叫 `PathStore.describePhoto`, 本次錄製送出 `describePhoto` 命令 ([§4.1.2](#sec-4-1-2)). 寫入期間兩個按鍵停用, 輸入欄唯讀, 返回鍵與點選對話框外皆沒有作用. 其他時候, 返回鍵與點選對話框外等同 "取消".
3. 寫入成功時關閉對話框, 並由 `saved` 通知. "製作影片" 對話框據此更新該張照片的描述與影片的全長. 描述已寫入檔案, 取消製作影片不還原它 (PES §10.4).
4. 寫入失敗時顯示共通 "儲存失敗" 的對話框 ([表 6-3](#tab-6-3)), 關閉後回到 "照片描述" 對話框, 保留輸入的文字. 路線檔案維持原狀.

由照片檢視畫面開啟的對話框, 於該張照片自清單消失, 或照片檢視畫面關閉 (例如路線移出地圖) 時隨之關閉, 與移除的確認相同. 儲存中不關閉. 尚未告知的儲存失敗保留到使用者按 "確定".

### <a id="sec-5-4-6"></a>5.4.6 製作影片前的搜尋

使用者選擇 "製作影片" 後, `ExportCoordinator.videoPhotos` 要求檔案存取權, 讀取路線檔案並尋找照片. 下列情形不顯示 "搜尋照片" 對話框:

- 使用者沒有授予檔案存取權時, 結果為 `null`, 依 [§9.3](#sec-9-3) 告知, 不顯示任何對話框.
- 路線檔案無法讀取時, 顯示影片 "製作失敗" 的對話框 ([表 6-3](#tab-6-3)), 之後不顯示 "製作影片" 對話框.
- 相簿無法查詢時, 顯示 "搜尋失敗" 的對話框, 關閉後顯示只供設定長度的 "製作影片" 對話框. 不視為沒有照片, 因此不詢問是否搜尋.

其餘情形, 下列條件皆成立時 `canSearch` 為 `true`, 先顯示 "搜尋照片" 對話框 (PES §10.4):

- 錄製軌跡沒有在相簿中找到的照片. 有照片而全部無法讀取時不詢問.
- 時間的完整程度 ([§5.2](#sec-5-2)) 為 `COMPLETE` 或 `PARTIAL`, 即顯示時間與速度的錄製軌跡.
- 不是接續錄製中的原檔.

使用者按 "搜尋" 後, 依下列步驟進行, 工作在背景執行緒由主 Activity 執行, 不啟動服務 (AD-20):

1. 對話框維持開啟並顯示處理中的標示, "搜尋" 與 "不搜尋" 停用, 返回鍵與點選對話框外皆沒有作用.
2. `TraceStatsCalculator.recordedPeriods` 列出各部分的時間, 即自該部分第一個帶 `t` 的點至該部分結束的時刻. 統計的總時間使用同一個函數計算 (AD-10, [§5.2](#sec-5-2)), 使停留在原地之後才暫停或結束時, 停留期間拍攝的照片也列入. 開始的時刻捨去不足一秒的部分.
3. `PhotoAlbum.cameraPhotosIn` 查詢 `DATE_TAKEN` 在全部期間的最早與最晚時刻之間, 或沒有 `DATE_TAKEN` 的照片, 再依 [§5.4.1](#sec-5-4-1) 判定是否由相機拍攝並取得拍攝時刻, 只取落在任一期間之內者. 拍攝於兩個部分之間 (例如暫停期間) 的照片因此不列入. 判定或取得拍攝時刻所需的 EXIF 無法讀取的照片略過, 其餘照常加入. 不以 `DATE_ADDED` 代替, 因為 EXIF 之後可以讀取時會得到另一個時刻.
4. `PathStore.addPhotos` 把找到的照片一次寫入路線檔案. 檔名與拍攝時刻和既有的紀錄相同者不重複加入, 包括目前在相簿中找不到者. 找到的照片中兩者皆相同的數張只加入一筆, 告知的張數亦以一張計. 沒有找到照片時不寫入.
5. 依 [§4.2.7](#sec-4-2-7) 的規則更新已開啟的路線與路線指稱. 檔案管理畫面開啟時重新掃描.
6. 對話框維持開啟, 再次以 `videoPhotos` 取得照片, 取得後不再詢問, 直接更換為 "製作影片" 對話框. 取得之後才更換, 使中間沒有不顯示任何對話框的時間. 照片加入後, 這次相簿無法查詢時, 不顯示 "搜尋失敗", 因為搜尋與加入皆已成功. 這時照常告知已加入的張數, 並依照片全部無法讀取的情形, 對話框只供設定長度. 加入的張數或沒有找到照片, 以該對話框內的文字告知 ([表 6-3](#tab-6-3)). 未採用限時訊息, 因為它會被對話框遮住. 路線檔案在這一步無法讀取時, 顯示影片 "製作失敗" 的對話框.

相簿無法查詢時顯示 "搜尋失敗" 的對話框, 照片無法寫入路線檔案時顯示共通 "儲存失敗" 的對話框 ([表 6-3](#tab-6-3)). 兩者關閉後皆顯示只供設定長度的 "製作影片" 對話框, 路線檔案維持原狀. 使用者按 "不搜尋" 時直接顯示只供設定長度的 "製作影片" 對話框. 搜尋開始前按返回鍵時不製作影片. 這些選擇不保存 (PES §10.4).

路線檔案在第 4 步一次寫成 ([§3.3](#sec-3-3)), 在此之前行程被結束時維持搜尋前的內容.

### <a id="sec-5-4-7"></a>5.4.7 實作時須成立的條件

本節的做法依賴手機上的媒體資料庫. 實作時須在手機上確認下列條件, 不成立時依各項所述修改本節:

- 相機存入照片後, 照片完成寫入時的 `DISPLAY_NAME` 與 `DATE_TAKEN` 之後不再改變. 任一項會改變時, 加入的紀錄之後無法找到照片, 須在兩者穩定之後才記錄.
- 照片在相簿中搬到其他資料夾, 或自垃圾桶復原後, `DISPLAY_NAME` 與 `DATE_TAKEN` 皆不變.
- 照片檔複製到另一支手機而檔名不變時, 該手機的 `DATE_TAKEN` 與原本的值相同, 精確到毫秒. 只在不足一秒的部分不同時, 改為拍攝時刻相差不足一秒即視為相同.
- 相機拍攝的照片有 `DATE_TAKEN`. 沒有時, 拍攝時刻取自 EXIF 或 `DATE_ADDED`, 前者在手機的時區改變後, 後者在照片搬移或複製後可能得到不同的值, 照片因此不再顯示.
- 位於垃圾桶的照片不出現在查詢的結果中.
- 刪除先前版本的照片複本並通知媒體掃描後, 複本自媒體資料庫的查詢結果消失. 不消失時, 路線的顯示不受影響, 因為 Jiudge 資料夾之內的檔案一律排除 ([§4.3.4](#sec-4-3-4)), 須修改的是 [§3.5](#sec-3-5) 通知的對象.

## <a id="sec-5-5"></a>5.5 地點索引, 搜尋與剖面圖上的地點

`PlaceIndexBuilder` 依下列規則建立地點索引:

- 以縮放 15 逐一讀取底圖涵蓋範圍內的圖磚, 取出具有 `name` 的點狀地物. 各類別的標籤依序為山頭 `man_made=summit_board`, 泥火山 `natural=volcano`, 谷 `natural=valley`, 鞍部 `mountain_pass=yes`, 瀑布 `waterway=waterfall`, 湧泉 `natural=spring`, 溫泉 `natural=hot_spring`, 登山口 `highway=trailhead`, 景點 `tourism=attraction`, 觀景點 `tourism=viewpoint`, 遺址 `historic=ruins`. 一個地物符合數個類別時, 取上述順序中的第一個.
- 海拔取地物的 `ele` 標籤開頭的數字, 四捨五入至整數; 山頭沒有 `ele` 時, 取名稱中的數字 (RudyMap 把高度寫入山頭的名稱). 山頭的名稱去除結尾的高度, 例如 "玉山主峰, 3952m" 寫為 "玉山主峰".
- 名稱相同, 類別相同, 且相距 5 m 以內的地物視為同一個, 只寫入一筆 (PES §4.5), 其中有海拔者優先. 跨圖磚重複出現的同一地物因此只有一筆.
- 鄰近地名取距離最近的 `place=city`, `town` 或 `village` 地物的名稱. `NearestSettlement` 以縮放 14 由座標所在的圖磚逐圈向外讀取這些地物, 取距離最近者, 上限為 30 km. 超過上限者 (例如海上) 不顯示鄰近的行政區.
- 建立的進度以已讀取的圖磚數計算, 每變動 1% 更新一次.
- 選擇搜尋結果時, 縮放不小於該類別的名稱在底圖上顯示所需者. 山頭與湧泉為 14, 泥火山與鞍部為 12, 谷與溫泉為 13, 其餘類別為 15.

`PlaceSearch` 依 PES §4.5 比對與排序, 名稱依 Unicode 碼位排列, 結果最多列出 50 個, 超過時於清單末尾提示輸入更完整的名稱. 名稱的比對以 `lowercase(Locale.ROOT)` 轉換後做子字串比對. 每次輸入改變即重新搜尋, 前一次搜尋尚未完成時先取消它.

`ProfilePlaces` 依 PES §8.4 標示剖面圖上的地點, 地點索引尚未備妥時不標示. 實作的規則如下:

- 路線與地點的距離, 以地點到路線折線的最短水平距離計算, 不限於路線的頂點. 一次經過中離地點最近之處, 以沿線距離標示.
- 路線與地點相距 50 m 以內時為經過該地點. 經過後, 路線離開該地點 100 m 以外, 再回到 50 m 以內, 為再次經過. 兩個門檻不同, 使路線在 50 m 附近徘徊時不重複標示.
- 地點與 `hide` 紀錄, 名稱相同, 類別相同且相距 5 m 以內時視為同一個 (PES §8.4).

## <a id="sec-5-6"></a>5.6 符號說明

`SymbolIdentifier` 以縮放 12 至 17 之中最接近目前縮放者讀取點選處的底圖地物. 搜尋範圍為 32 dp 換算的地面距離, 限制在 4 m 至 25 m (PES §4.6). 候選的排列, 有中文名稱對照者在前, 其次是帶 `name` 或 `ref` 的地物; 順序相同時, 與點選處距離近者在前. 符號的中文名稱對照為隨 App 安裝的 `symbols.json`.

候選依下列規則取得:

- 範圍內的點狀地物與線條, 以及點選處位於其內或邊緣在範圍內的色塊, 全部列入. 點選處在色塊內時, 距離為 0 m.
- 等高線不列入, 它幾乎處處都在搜尋範圍內. 底圖用於遮蓋海域的陸地 (`natural=nosea`) 不列入; 海域只在點選處沒有這種陸地時列入.
- 標籤相同的線條與色塊只留最近的一段, 因為底圖把同一條步道分成數段.

## <a id="sec-5-7"></a>5.7 座標

座標的換算依下列規則 (PES §4.4):

- TWD97 二度分帶為 GRS80 橢球的橫麥卡托投影, 尺度 0.9999, 東偏 250,000 m, 北偏 0 m, 中央經線東經 121 度或 119 度.
- TWD67 二度分帶的橢球為 a = 6,378,160 m, 1/f = 298.25, 投影的參數與 TWD97 相同. WGS84 換算為 TWD67 時, 先把經緯度 (高度取 0 m) 依 GRS80 換為地心座標 (X, Y, Z), 以下式得到 TWD67 的地心座標 (X', Y', Z'), 再依 TWD67 的橢球換回經緯度, 最後投影為二度分帶. TWD67 換算為 WGS84 時依相反的順序, 下式以反解計算. 式中 rX = -7.968", rY = -3.5498", rZ = -0.4063" 換為弧度, s = 1 + 18.2 x 10^-6. 旋轉的符號依座標框架的慣例, 不可改為位置向量的慣例; 這組參數只在座標框架的慣例下與基本控制點的 TWD67 成果相符.
```text
X' = 730.160 + s (X - rZ Y + rY Z)
Y' = 346.212 + s (rZ X + Y - rX Z)
Z' = 472.186 + s (-rY X + rX Y + Z)
```

- 中央經線的判定沿用下列四個範圍框. 點落在任一框內時使用東經 119 度, 其餘使用東經 121 度. 金門 (北緯 24.30 至 24.60 度, 東經 118.15 至 118.55 度), 烏坵 (北緯 24.94 至 25.05 度, 東經 119.40 至 119.51 度), 澎湖 (北緯 23.13 至 23.84 度, 東經 119.25 至 119.76 度), 馬祖 (北緯 25.91 至 26.43 度, 東經 119.88 至 120.55 度).
- TWD67 只在中央經線為 121 度的地區與澎湖框內提供. 金門, 烏坵與馬祖框內, `CoordinateFormat.format` 回傳 `null`, 輸入的二度分帶數字也不解讀為 TWD67.
- 輸入的 WGS84 座標不在地圖資料涵蓋範圍 (範圍的定義見下一項) 之內時, 沒有結果.
- 輸入的一組二度分帶數字, 依 TWD97 與 TWD67, 東經 121 度與 119 度四種解讀分別換回經緯度, 只保留落在地圖資料涵蓋範圍 (底圖的範圍, 底圖無法讀取時為北緯 21.5 至 26.6 度, 東經 118.0 至 122.3 度) 之內, 且換回的經緯度再依上述規則判定的分帶與該解讀相同的結果.

## <a id="sec-5-8"></a>5.8 比例尺與畫面距離

比例尺依手機螢幕的實際像素密度定義, 即畫面上 1 cm 代表的地面距離 (PES §7 所稱的比例尺). 比例尺 1:N 時每像素的地面距離為 N x 0.0254 / `xdpi` 公尺, `xdpi` 取 `DisplayMetrics.xdpi`. 本文件中以 dp 規定的地圖上的長度, 以 `DisplayMetrics.density` 換算為像素. 以 dp 規定的長度換算為地面距離時, 以畫面中心的緯度與目前的縮放計算每像素的地面距離.

地圖上單擊路線與現在位置標記的判定, 以畫面距離 24 dp 為容差, 即以標記的中心或路線畫出的線為中心的 48 dp 點選範圍 (UX §4.10). 照片標記的點選範圍為 48 dp 見方的正方形, 數個標記皆在範圍內時取中心最近者. 依序判定照片標記, 按鍵是否隱藏, 現在位置標記與路線, 取第一個符合者 (PES §9.8). 按鍵隱藏時, 點選照片標記以外之處只恢復按鍵. 路線以平滑後畫出的線判定, 使用者點的是看到的線. 數條路線皆在容差內時, 顯示 "選擇路線" 對話框 ([表 6-3](#tab-6-3)).

## <a id="sec-5-9"></a>5.9 路線的畫法

`PathPainter` 依 UX 規格書第 5 章的層次, 顏色與順序, 以下列數值與規則畫出路線. 這些規則使重疊的路線可以切換檢視 (UX 表 9-1 的 C4), 使樣式不同的各種路線與坡度色清楚可辨, 並在步道在上開關開啟時使底圖的階梯等符號顯示在路線之上 (UX 表 9-1 的 C5). 線的尺寸與畫法須符合 PES §7 的驗收條件. 長度單位 dp 為密度無關像素.

線的斷面如[表 5-3](#tab-5-3), 各層皆置中於路線.

> <a id="tab-5-3"></a><small>表 5-3. 路線的斷面</small>

| 層&numsp;&numsp;&numsp;&numsp; | 寬&#8288;度&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 繪製 |
|:---|:---|:---|
| 外框 | 14 dp | 疊圖黑, 路線兩側各露出 2 dp. 只在選擇中的路線畫 |
| 描邊 | 10 dp (總寬) | 坡度開關關閉時, 疊圖描邊色. 每次經過的部分先畫整段的描邊, 再畫種類色 |
| 種類色 | 7.5 dp | 坡度開關關閉時 |
| 邊線 | 10 dp (總寬) | 坡度開關開啟時, 種類色, 兩側各露出 1.25 dp. 每次經過的部分先畫整段的邊線, 再畫分隔線與核心 |
| 分隔線 | 7.5 dp | 坡度開關開啟時, 疊圖描邊色, 畫在邊線之上, 兩側各露出 0.75 dp |
| 核心 | 6 dp | 坡度開關開啟時, 坡度色 |

總寬 10 dp 使路線清楚可見而不遮住過多底圖. 坡度開關開啟時, 邊線與分隔線在兩側合計佔 4 dp, 核心因此為 6 dp, 仍足以辨認五級坡度色. 步道在上開關開啟時, 標示連同白邊窄於總寬之處, 兩側仍露出路線的顏色; 總寬不隨縮放改變, 標示則隨地圖放大而變寬, 寬於總寬時蓋滿路線 (PES §7). 外框不計入總寬. 線端為平頭, 接合為圓角. 同一路線相接的兩段重疊 0.5 dp, 使接縫不露出底圖. 在路線的兩端, 描邊延長 1.5 dp, 邊線延長 2 dp, 分隔線延長 0.75 dp, 外框延長 3.5 dp, 包住端點. 坡度分級改變處, 核心直接換色 (UX §5.2). 坡度開關開啟時, 沒有海拔的路段不畫分隔線與核心, 只露出邊線的種類色.

坡度開關開啟時, 核心的分段以 [§5.2](#sec-5-2) 的分段為基礎, 依下列規則合併過短者 (PES §7):

- 在目前的縮放下短於 24 dp 的分段為過短. 由最短的一段開始, 併入前後相鄰的兩段中坡度較接近者.
- 合併後的分段, 以兩端的海拔差與沿線長度計算平均坡度, 依[表 5-2](#tab-5-2) 重新分級. 與相鄰的分段同級時合為一段.
- 重複上述兩步, 直到沒有過短的分段, 或過短的分段沒有可以合併的對象為止.
- 不跨越不相連的部分合併, 也不與沒有海拔的分段合併.
- 縮放改變時, 由 [§5.2](#sec-5-2) 的分段重新合併, 不由上次合併的結果繼續. 放大後, 先前被合併的分段因此重新出現.

線的形狀依下列規則, 以 [§5.8](#sec-5-8) 的換算處理 dp 與公尺:

- 沿線等距重取樣, 間隔為 2.5 dp 與 2 m 換算後的較大者.
- 對重取樣後的 x 與 y 各做兩次移動平均, 每次的半寬為 round(8 dp / 4 / 重取樣間隔) 個點. 兩端的視窗依剩餘點數縮小, 端點不動. 視窗只修圓定位的鋸齒, 再大會使之字形的路線離開步道.
- 路線畫在平滑後的位置上, 不偏移.

路線重複經過同一處時, 依下列規則決定每一點是**第幾次經過**, 以及何者在上 (PES §7):

- 沿行進的順序逐點判定. 與同一路線較早的點相距在判定距離以內, 且沿線相距大於判定距離的 6 倍時, 該點的次數為那些點中最大的次數加 1; 沒有這樣的點時為第 1 次. 折返處前後的沿線距離不足 6 倍, 因此次數增加時, 自該點往回, 並自它先前經過的同一處往前, 兩者沿途相距皆在判定距離以內而會合時, 以會合之處為折返點, 較大的次數自折返點起算. 判定距離為總寬與 15 m 換算後的較大者, 15 m 涵蓋兩次定位的誤差.
- 次數相同的連續各點為一段. 沿線短於判定距離 3 倍的段併入前一段, 使次數不因定位的飄移而反覆改變.
- 各段整段繪製. 已開啟的路線, 最上層的次數為 `topPass`, 預設為 1, 其餘次數小者較上層. 錄製中的錄製軌跡, 編輯中的規劃路線與量測的路線 (`topPass` 為 0), 次數大者較上層, 使後經過的部分一律在先經過者之上 (PES §7).
- "切換去回程" 的有無以 15 m 為判定距離, 路線每 5 m 取樣一點且不平滑, 不隨縮放改變. 任一點的次數大於 1 時, 路線卡的 "更多" 選單有此項, 切換時的最大次數亦依此判定.

方向箭頭沿平滑後的線長, 第一個在 32 dp, 之後每 64 dp 一個, 距線的兩端 14 dp 以內不畫. 箭頭的方向取該處前後各 3 dp 的兩點. V 形的半寬 2.25 dp, 深 2.4 dp, 先畫 2.9 dp 寬的疊圖黑, 再畫 1.5 dp 寬的白色, 圓端. 被同一路線的其他次經過蓋住的段不畫箭頭, 其他次經過指與箭頭相距在判定距離以內, 且沿線相距大於判定距離, 也大於直線距離 3 倍的部分; 與較上層的路線的中心線相距在總寬的一半以內之處亦不畫. 箭頭由上層的路線開始放置, 中心相距小於 14 dp 者略去後放置者; 路線重複經過同一處, 且最上層不是第 1 次時, 由路線的終點往回放置, 使折返處留下的箭頭與在上的方向一致.

標示層依下列規則取出與繪製 (AD-13, UX §5.1):

- `MarkingTheme` 讀取已安裝的地圖樣式, 只保留上層規則的 `k` 含 `highway` 的 `line` 元素, 其餘的線, 面, 文字, 圖示與地形陰影皆移除, 規則的結構與樣式選單不變. 半透明的線與以圖樣填色的線一併移除.
- 道路的線寬乘以 0.4, 使路線較容易在兩側露出. `highway` 的值含 `steps`, `path`, `footway`, `track`, `bridleway`, `cycleway`, `byway` 或 `pedestrian` 者為步道, 線寬不變; 其餘為道路.
- 白邊為另一份相同的規則, 排在前面, 線的顏色改為白色, 線寬乘以 1.7, 並取消虛線. 全部的白邊因此畫在全部的標示之下, 步道的虛線之間為白色.
- 結果保存在記憶體中, 開啟地圖檢視與地圖資料清單更換時重新產生. 地圖樣式無法讀取或解析時, 依地圖樣式無法讀取處理 ([§4.2.2](#sec-4-2-2)).
- 標示層以獨立的圖磚快取繪製, 背景透明, 設定與底圖的圖磚快取相同. 圖磚尚未繪出時, 以往上至多 4 級的較小縮放的圖磚放大代替. 不需要標示層時釋放它的圖磚. 使用者開啟步道在上開關後, 標示隨圖磚繪出而逐步出現, 尚未繪出之處路線維持在上.
- 圖磚快取位於 `cacheDir` 的 `map-tiles/`, 每次開啟地圖資料皆建立新的快取, 使更換版本後不出現舊的圖磚. 行程第一次使用時刪除先前行程留下的內容.
- 地名在縮放改變而新的圖磚尚未齊備時, 沿用原本的版面至多 1000 ms, 放大的比例限於 0.5 至 4 倍, 避免地名逐塊出現. 使用者選擇的地點固定顯示的名稱 (PES §4.5) 由 `MapScreenState` 的標記繪製, 不使用底圖的地名, 因為圖釘會蓋住底圖中位於符號上方的地名. 底圖不繪製該處的地名, 該處的符號先於其他地名取得位置, 以 1.5 像素的容差辨識; 與圖釘或其名稱重疊的其他地名與圖示不顯示.
- 步道在上開關關閉時, 不繪製也不疊上標示層, 下一項的離屏圖層一併省略.
- 步道在上開關開啟時, `PathPainter` 以離屏的圖層先畫全部的路線, 再以 `PorterDuff.Mode.SRC_ATOP` 疊上標示層, 標示因此只出現在路線的範圍內. 離屏的圖層以路線的外接矩形與畫面的交集為界, 不涵蓋整個畫面, 以縮短重繪的時間. 方向箭頭畫在離屏的圖層之後.
- 地名與圖示由 `LabelOverlay` 畫在路線, 標示層與方向箭頭之上, 里程標記, 起點與終點等標記再畫於其上 (UX §5.7).

標記的形狀與顏色依 UX 規格書 5.3 至 5.6, 尺寸如[表 5-4](#tab-5-4). 外圈與描邊的寬度皆在直徑之外.

> <a id="tab-5-4"></a><small>表 5-4. 疊圖標記的尺寸</small>

| 標記 | 尺寸 |
|---|---|
| 旗幟的位置圓圈 | 外半徑 6 dp, 為種類的顏色; 內白半徑 3.5 dp; 圓外有 1 dp 白邊 |
| 旗桿 | 由圓圈中心起高 35 dp, 寬 2.5 dp, 兩側各有 1 dp 白邊 |
| 旗面 | 寬 24 dp, 高 17 dp, 上緣低於旗桿頂端 1.5 dp. 上下緣各為一段三次貝茲曲線, 兩個控制點分別向上與向下偏移 3.5 dp. 外緣先以 3 dp 寬的白色描邊, 再畫 1 dp 寬的疊圖黑邊線 |
| 起點旗面的三角形 | 高 9.2 dp; 底邊在旗面中心左側 3.4 dp, 尖端在中心右側 5 dp |
| 終點旗面的方格 | 4 欄 3 列 |
| 規劃路線的點 | 直徑 8 dp, 編輯中為 12 dp, 外圈 2 dp |
| 量測的點 | 直徑 10 dp, 外圈 2 dp |
| 不能移除的路段兩端的點 (編輯中) | 邊長 10 dp, 外框 2 dp |
| 照片標記 | 縮圖邊長 36 dp, 白色邊框 2.5 dp, 外圈 1.5 dp, 外緣的圓角 8 dp |
| 合一的照片標記的張數 | 圓的直徑 18 dp, 兩位數以上時加寬, 外圈 1.5 dp. 圓心位於縮圖的右上角 |
| 里程標記與總距離 | 外框 1.5 dp |
| 疊圖上的文字 | 描邊 1.5 dp |
| 暫定的連線 | 點的直徑 2 dp, 間隔 4 dp |
| 現在位置, 衛星定位與位置過舊 | 直徑 16 dp, 外圈 3 dp |
| 現在位置, 網路定位 | 直徑 16 dp, 位置藍的圓環 4 dp, 外圈 2 dp |
| 現在位置的陰影 | 半徑 13 dp, 黑色 28% 不透明, 向下偏移 1 dp |
| 現在位置的方向扇形 | 張角為朝向誤差的兩倍, 限於 30 至 90 度, 沒有誤差值時為 60 度; 半徑 48 dp, 由中心的 60% 不透明漸至外緣的 15%; 兩側邊線 1.5 dp, 70% 不透明 |
| 現在位置的精度圓 | 填色 12% 不透明, 外框 1 dp, 40% 不透明. 半徑不大於 8 dp 時不畫, 因為它被位置的圓點蓋住 |
| 準心 | 每臂長 10 dp, 寬 2 dp, 中央的空白直徑 6 dp |
| 使用者指定的地點 | 圖釘高 36 dp, 描邊 1.5 dp. 名稱在圖釘頭部的右側, 相距 4 dp, 與頭部的中心等高, 字級隨手機的設定改變 |
| 辨識到的符號 | 圓圈直徑 32 dp, 寬 3 dp |
| 候選符號 | 直徑 10 dp, 外圈 2 dp |

編輯中或量測中, 其他路線的不透明度為 40%, 包括尚未加入任何點時. 有選擇中的路線時, 其他已開啟的路線連同其標記為 40%, 錄製中的錄製軌跡維持 100%.

標記依下列規則放置:

- 標記畫在實際位置上. 地圖旋轉時, 標記與文字以畫面座標繪製, 保持正立 (AD-2).
- 起點旗與終點旗的旗面平常朝右. 同一條路線的兩面旗皆朝右時, 若旗面互相重疊, 或任一旗面蓋住另一面旗的位置圓圈, 則畫面上位置較左者朝左, 較右者朝右; 水平位置相差不足 1 像素時起點旗朝左, 終點旗朝右.
- 旗面的方向不因靠近畫面邊緣而改變, 不同路線的旗幟之間不避讓. 旗面朝左時, 起點旗面的三角形仍朝右.
- 同一條路線的兩面旗重疊時, 畫面上位置較低者後畫.
- 路線的長度為 0 時, 例如規劃或量測只放下一點, 只畫起點旗 (PES §7).
- 錄製中與已暫停的錄製軌跡只畫起點旗 (PES §7).
- 里程開關開啟時, 已開啟的路線, 編輯中的規劃路線與量測的路線畫出里程標記與總距離, 錄製中的錄製軌跡不畫 (PES §7). 里程標記的間隔依序試 1, 2, 5, 10 km, 取第一個使相鄰兩個里程標記 (含最後一個標記與終點的總距離) 的外框皆不重疊者; 四者皆重疊時不顯示里程標記, 只顯示總距離 (PES §7). 里程標記的外框寬為文字寬加 8 dp, 高為字高加 2 dp, 圓角 8 dp, 置中於實際位置.
- 總距離與終點旗的位置圓圈外緣 (半徑 6 dp, 不含白邊) 相隔 3 dp; 編輯中與量測中改為與準心的十字末端 (距中央 14.5 dp, 含白邊) 相隔 3 dp, 因為加入一點之後準心即在終點上, 十字不得蓋住數字. 位置依右, 左, 下, 上的順序, 取第一個不與地圖上任何旗幟 (位置圓圈, 旗桿與旗面) 及照片標記重疊的位置. 四個位置皆重疊時放在右側.
- 起點旗, 終點旗與各點一律畫出 (PES §7), 各點畫在旗幟之下. 之後依總距離, 里程標記, 方向箭頭的順序放置, 總距離與里程標記皆由選擇中的路線先放置, 標記的外框與已放置者重疊即略去 (PES §7), 總距離除外. 里程標記是否與旗幟重疊, 以位置圓圈, 旗桿與旗面各自的實際範圍判定, 不以包住整面旗的矩形判定. 照片標記一律畫出, 與它重疊的里程標記略去.

路線的幾何 (重取樣, 平滑與第幾次經過) 依縮放計算. 縮放的手勢結束時, 路線集合改變時, 或路線的點改變時, 在背景執行緒重新計算; 計算完成前以縮放的比例放大或縮小上一次的結果顯示. 地圖旋轉不改變幾何, 不重新計算. 錄製中的錄製軌跡每寫入一點, 只重算平滑視窗所及的尾段與新增的部分.

地圖繪製元件的圖磚快取以 mapsforge 的 `AndroidUtil.createTileCache` 建立, 螢幕比例 (`screenRatio`) 參數為 2.0. 這是 AD-2 所規定的圖磚快取容量. mapsforge 以畫面所需的圖磚數乘以螢幕比例決定快取可容納的圖磚數, 2.0 使地圖轉到斜角時, 畫面角落超出未旋轉範圍的圖磚仍在快取中, 不顯示空白.

圖磚依下列規則繪製, 使啟動後儘早看到地圖:

- 開啟地圖資料後, 畫面內的圖磚第一次全部繪出之前, 不繪製畫面外的圖磚. 底圖與標示層各自依此規則安排. 畫面內的圖磚由地圖的中央, 縮放, 角度與檢視的大小決定, 不等待定位. 在那之後不再限制, 依與畫面中央的距離繪製, 使快速拖曳時畫面外的圖磚來得及準備.
- 地形陰影由 `ParallelShading` 計算, 結果與 mapsforge 的 `SimpleShadingAlgorithm` 逐位元組相同. 它把高程檔依列分為 16 段, 以 `ForkJoinPool` 的共用執行緒同時計算. 沒有海拔的點取正上方的值, 第一列取左側的值, 因此各段先求出上一段最後的有效值, 再開始計算. 高程檔不完整時改用 `SimpleShadingAlgorithm`. 未直接採用 `SimpleShadingAlgorithm`, 因為它以一個執行緒處理整個高程檔, 圖磚都須等待它完成.

## <a id="sec-5-10"></a>5.10 剖面圖

`ProfileChartPainter` 依 UX 規格書第 6 章畫出剖面圖. 本節沿用該章的兩個名稱, **圖面**指剖面圖佔用的整個矩形範圍, 包括座標軸的刻度與文字, **繪圖區**指圖面中兩軸之內的範圍.

圖面不隨手機的深色模式改變 (PES §11.2). 底色為淺色的表面色, 不加外框, 四角為 M3 形狀等級的中. 圖面上的各元素皆取淺色值, 包括曲線, 座標軸的刻度與文字, 格線, 十字游標與游標點, 資訊方塊與其中的文字, 關閉游標鍵, "移除" 鍵, 地點的標記與名稱, 以及相接處的虛線. `ChartColors` 因此一律傳入淺色一組的值, 曲線以 `SlopeScale.color` 著色. 資訊方塊疊在統計數據之上時 ([§6.7](#sec-6-7)) 同樣取淺色值. 圖面與資訊方塊各自以固定為淺色的 `JiudgeTheme` 包住, 後者包在資訊方塊的元件之內, 使兩種位置共用同一個設定. 圖面的底色與圓角以 `Surface` 畫出, 不由 `ProfileChartPainter` 畫. 統計畫面與存成的圖片使用同一組 `ChartColors`. `JiudgeTheme` 一併提供 `ColorScheme`, 延伸色彩與 "是否為深色畫面" 的值, 圖示依後者選用檔案, 因此關閉游標鍵等圖面上的圖示同樣取不帶 `_dark` 的檔案 ([§6.7](#sec-6-7)). 只替換 `ColorScheme` 時, 圖示仍會取深色畫面的檔案. 高程資料無法讀取時不畫圖面, 該處以畫面內的文字告知 (M105).

統計數據的上坡與下坡箭頭位於圖面之外. 在統計畫面與存成的圖片中, 兩處的箭頭顏色皆取自 `SlopeClass.arrowColor`, 它使向上箭頭 (累計爬升與上坡里程) 取 `SlopeScale.color` 的陡上坡色值, 向下箭頭 (累計下降與下坡里程) 取陡下坡色值, 深色畫面亦同 (UX 第 6 章).

下列規則由本文件規定:

- 以距離為橫軸時, 曲線的點為 [§5.2](#sec-5-2) 的 30 m 取樣點. 以時間為橫軸時, 曲線由錄製的點與取樣點依經過時間合併而成, 錄製點的海拔由前後的取樣點依距離內插, 取樣點的經過時間由前後的錄製點依距離內插 (PES §8.3). 有時間範圍以外的部分不畫. 只在時間橫軸略去看不出差別的點, 即同一行像素內只保留第一個, 最高, 最低與最後一個.
- 縱軸的上下限為刻度間距的整數倍, 取能包含可見範圍內最低與最高海拔的最小範圍 (PES §8.2). 縱向的誇大以 25 倍為上限, 超過時擴大縱軸的範圍, 使平坦的路線不被畫成陡峭的曲線. 以時間為橫軸時, 計算誇大倍率所用的橫向距離至少取 300 m.
- 橫軸的可見範圍最小為 300 m, 以時間為橫軸時最小為 5 分鐘.
- 刻度的間距取使相鄰刻度在畫面上相距至少 48 dp 的最小者. 海拔與距離的間距取自 1, 2, 5 乘以 10 的整數次方; 時間取自 1, 2, 5, 10, 20, 30 分, 以及 1, 2, 5 乘以 10 的整數次方小時. 距離的刻度在可見範圍的終點不足 1 km 時以公尺, 否則以公里標示; 時間的刻度以 "時:分" 標示.
- 橫軸最右側的刻度文字向左移, 使它與圖面的右緣相距至少 6 dp; 移動後與前一個刻度文字重疊時略去.
- 游標位於最接近手指的取樣點. 拖曳時, 手指與某個地點標記的水平距離不大於 8 dp, 游標即吸附到該地點, 也就是移到它的取樣點, 資訊方塊因此列出該地點 (PES §8.2). 範圍內有數個地點時取水平距離最小者, 距離相同時取下述名稱的優先順序在前者. 吸附只依手指的水平位置判定, 不依拖曳的速度與方向, 同一個位置的結果因此固定. 8 dp 小於點選標記的 24 dp, 使地點密集時仍有可停留的取樣點. 吸附的距離以畫面計算, 放大橫軸後, 吸附範圍涵蓋的取樣點因此減少. 縮放, 平移與切換橫軸時, 游標維持在同一個取樣點 (PES §8.2, §8.3). 游標的資訊方塊依下一項放置, 使資訊不遮住曲線 (PES §8.2).
- 資訊方塊的候選位置沿繪圖區的上緣與下緣, 每 8 dp 一個, 距繪圖區邊緣 8 dp. 與曲線相距不足 4 dp 或遮住游標點的位置排除. 其餘依序優先取不遮住地點標記與名稱者, 不遮住游標垂直線者, 離游標垂直線最遠者, 同樣合適時取上緣; 游標在可見範圍外時, 以繪圖區中央為游標位置計算. 原位置在前兩項不遜於其他位置, 且位於同一緣, 左側或右側相距 8 dp 以內的位置仍可用時, 取其中最接近者, 使方塊不頻繁移動, 內容改變而寬度不同時亦同. 資訊方塊只在完整放得下時顯示於圖面內. 它的寬度或高度超過繪圖區內縮 8 dp 的範圍, 或沒有可用的位置時, 不壓縮欄寬, 改放在圖面之外, 排列依 [§6.12](#sec-6-12).
- 繪圖區之上保留 22 dp, 右方 12 dp. 左側保留的寬度容納四位數的海拔; 刻度的文字較寬時 (五位數或負值, 出現於很長的路線) 依最寬者加大. 軸的刻度文字與繪圖區相隔 6 dp, 橫軸相鄰的刻度文字至少相隔 8 dp. 地點名稱與標記相隔 2 dp. 不相連部分相接處的虛線, 線段 6 dp, 間隔 4 dp.
- 地點的名稱依優先順序逐一放置, 山頭在前, 其中海拔高者優先, 其他類別在後; 順序相同時, 沿路線在前者優先 (PES §8.4). 每個名稱依標記的上, 下, 右, 左的順序, 取第一個不超出繪圖區, 也不與已放置的名稱及其他地點的標記重疊的位置; 四個位置皆不成立時只畫標記. 縮放與平移後重新放置. 名稱超過 8 個字時只顯示前 8 個字並加刪節號.
- 先沿整條曲線以疊圖黑畫出比曲線寬的底線, 畫完後才在其上畫各段坡度色, 使相鄰兩段之間不出現黑色接縫. 底線露出於曲線兩側的部分即 UX 規格書第 6 章的細邊, 使鵝黃與水藍在淺色的圖面上清楚. 曲線依坡度分段著色, 換色處落在相鄰兩個取樣點距離的中點 ([§5.2](#sec-5-2)), 轉折處不留缺口. 以時間為橫軸時, 兩個部分之間以水平線連到下一段的起點. 曲線下方不填色.
- 尺寸如下. 曲線 4 dp, 底線 5.5 dp, 即曲線兩側各露出 0.75 dp. 格線, 十字游標與不相連部分相接處的虛線 1 dp. 游標點直徑 10 dp, 外圈 2 dp. 地點的標記直徑 6 dp, 外圈 1.5 dp. 地點名稱的描邊 1.5 dp.

## <a id="sec-5-11"></a>5.11 圖片

存成的圖片寬 1080 像素, 格式與內容依 PES §10.3, 外觀依 UX 規格書 §7.1. 區塊由上而下為名稱與日期, 地圖, 剖面圖, 統計數據, 來源的標示. 地圖由 `MapImageRenderer` 分層繪製, 路線與標記由 `PathPainter` 依 UX §5.7 的順序畫在其間; 剖面圖由 `ProfileChartPainter` 繪製. 圖片與影片的來源標示使用同一份文字, 列出下列來源的名稱, 以及授權條款要求標示的事項:

- 地圖, 即魯地圖.
- 地圖資料, 即 OpenStreetMap.
- 高程資料的原始提供者. 路線所在的地區採用不同的高程資料時, 列出該地區的提供者.
- 地圖樣式, 即 Elevate.

標示的逐字文字如下, 每一來源一行, 使用該字級放不下時換行:

- 「地圖：魯地圖 rudymap.tw」
- 「地圖資料：© OpenStreetMap contributors（ODbL）openstreetmap.org/copyright」
- 路線經過馬祖, 烏坵與北方三島以外的地區時, 「高程：內政部20公尺網格數值地形模型資料，由魯地圖轉換（政府資料開放授權條款-第1版）」
- 路線經過馬祖, 烏坵或北方三島時, 「高程：ALOS World 3D - 30m（JAXA），由魯地圖轉換」
- 「樣式：Elevate by Tobias Kühn（CC BY-NC-SA 3.0）」

`ElevationSource` 以路線的點是否位於下列範圍判定高程資料的提供者. 範圍以緯度與經度的下限至上限表示, 馬祖為 25.91 至 26.43, 119.88 至 120.55; 烏坵為 24.94 至 25.05, 119.40 至 119.51; 北方三島為 25.40 至 25.66, 121.90 至 122.13.

圖片的尺寸以 1 dp 等於 3 像素換算, 寬度因此為 360 dp. 字級不受手機的字級設定影響. 各區塊的尺寸如下:

- 內容的左右各留 16 dp, 地圖不留.
- **名稱與日期**. 上方留 20 dp, 下方留 16 dp, 兩者相隔 4 dp. 名稱不截斷, 放不下時換行.
- **地圖**. 高度依路線的長寬比, 介於 240 與 420 dp. 路線的中心線與邊緣相隔至少 20 dp, 起點旗, 終點旗與總距離與邊緣相隔至少 6 dp, 總距離以左右各 72 dp, 向下 28 dp 計.
- **剖面圖**. 上方留 8 dp, 高 180 dp, 左側留 8 dp.
- **統計數據**. 各組的上下各留 16 dp, 以 1 dp 的分隔線隔開. 標題之下 8 dp, 列距 12 dp, 欄距 8 dp. 每組為二至四欄, 取每個項目皆放得下的最多欄數. 坡度的箭頭為 20 dp, 與文字相隔 2 dp. 時間不完整或不顯示的說明位於第一組之後.
- **來源的標示**. 上方留 12 dp, 下方留 16 dp.

地圖以整數的縮放繪製, 圖磚的邊長取 640 至 1216 像素之間 64 的倍數, 以補足縮放的小數部分, 因此不必放大或縮小. 縮放的上限等同圖磚為 256 dp 時的縮放 17. 只有像素數超過上限或記憶體不足而縮放減 1 時, 才把地圖放大至原來的大小.

地點索引尚未備妥時, 剖面圖不標示地點, 也不等待. 高程資料無法讀取時, 圖片仍列出高程資料的提供者, 因為地圖的等高線同樣取自該資料.

調整上列數值時, 須符合下列判定條件:

- 圖片中的地圖框住整條路線, 路線的任何部分不被裁切, 也不被其他區塊遮住.
- 路線的樣式符合 [§5.9](#sec-5-9), 方向箭頭, 起點旗與終點旗可見, 旗幟不超出地圖區塊.
- 剖面圖的地點名稱不互相重疊 (UX 表 9-1 的 C25).
- 文字不被裁切, 不超出圖片.
- 長路線使地圖的像素數超過 `MapImageRenderer` 的上限時, 降低縮放, 不失敗.

## <a id="sec-5-12"></a>5.12 影片

影片的內容依 PES §10.4, 外觀的原則依 UX 規格書 §7.2, 製作的步驟依 AD-15. 影片不讀取照片, 里程, 坡度與步道在上四個開關的設定項 (PES §10.4). 本節依序規定影片的分段與照片 ([§5.12.1](#sec-5-12-1)), 視角 ([§5.12.2](#sec-5-12-2)), 地形與貼圖 ([§5.12.3](#sec-5-12-3)), 路線, 旗幟, 指北針, 山頭與文字 ([§5.12.4](#sec-5-12-4)), 以及編碼與判定條件 ([§5.12.5](#sec-5-12-5)). 本節的數值於實作時依 [§5.12.5](#sec-5-12-5) 的判定條件調整, 調整後寫入本節. 調整後仍須符合 PES §10.4 規定的內容.

畫面為 1080 x 1920 像素, 每秒 30 格. 本節的像素皆以此畫面計算.

### <a id="sec-5-12-1"></a>5.12.1 分段與照片

影片的長度由使用者在 "製作影片" 對話框以滑桿設定, 最短 30 秒, 最長 60 秒, 每 5 秒一級, 預設 45 秒. 每次開啟對話框時恢復為預設值. 這個長度不含照片, 照片的時間另外加上, 使推進的快慢不受照片的張數影響.

影片依序分為三段, 照片插在推進段之中:

- **片頭**, 2 秒. 以斜俯視角呈現整條錄製軌跡, 顯示名稱與開始錄製的日期, 沒有時間時不顯示日期. 最後 0.5 秒, 錄製軌跡淡出, 推進的位置在起點淡入, 使移動開始時地圖上沒有錄製軌跡.
- **推進**, 秒數為設定的長度減去片頭與片尾的 5 秒, 預設為 40 秒, 不計照片. 由起點推進到終點, 已走過的部分逐步畫出, 並顯示該處的距離, 錄製時刻與海拔. 依 PES §10.4 不顯示錄製時刻者, 資訊方塊沒有時刻一欄, 片尾的統計數據沒有總時間. 推進的速度依沿線距離等速; 錄製區段之間的空隙依直線推進, 不畫線.
- **片尾**, 3 秒. 以斜俯視角呈現整條錄製軌跡與統計數據.

影片因此在開始時顯示整條錄製軌跡, 移動前清除, 移動途中只留下已走過的部分, 結束時再次顯示整條. 觀看者據此分辨走過與尚未走到的部分, 地圖上的步道也不被尚未走到的錄製軌跡遮住.

照片依下列規則出現:

- 推進到照片的位置時, 推進暫停, 照片由地圖上的拍攝位置放大到下列規定的範圍, 結束時縮回原處, 再繼續推進. 放大與縮回各 0.4 秒.
- 沒有描述的照片共 2 秒, 包含放大與縮回的時間. 有描述的照片另加閱讀的時間, 為描述的字數除以每秒 9 字, 進位至 0.1 秒, 例如 18 字為 4 秒, 60 字為 8.7 秒. 2 秒中照片完整顯示的時間只有 1.2 秒, 不足以讀完描述.
- 相鄰兩張照片的位置, 在推進中相隔不到 1 秒時, 兩張接連顯示, 以 0.3 秒的淡入銜接, 中間不縮回地圖, 避免畫面反覆縮放.
- 照片以 92% 不透明的遮罩色為底, 完整顯示, 不裁切. 解碼時長邊不低於 1,920 像素.
- 沒有描述的照片以整個畫面為範圍, 置中並放到最大.

照片的描述依下列規則顯示 (PES §10.4), 描述不疊在照片上, 照片因此不被遮住:

- 描述為白色, 粗細 400, 字級 44 像素, 行高 62 像素, 行寬上限 924 像素 (一行 21 個全形字), 置中對齊, 最後一行的下緣位於 1,800 像素.
- 一行放不下時依 Unicode 的斷行規則換行, 至多三行. 一個英文詞超過一行時, 該詞逐字換行. 因斷行的位置或較寬的字元而超過三行時, 字級每次減少 2 像素, 行高隨字級等比例縮小, 直到三行放得下, 不截斷.
- 有描述的照片以畫面上緣至描述第一行上緣以上 40 像素為範圍, 置中並放到最大. 三行時範圍的高度為 1,574 像素, 直式 3:4 的照片 (1,080 x 1,440 像素) 仍以全寬顯示.
- 描述在照片放大的最後 0.2 秒淡入, 縮回的最初 0.2 秒淡出. 兩張照片接連顯示時, 描述隨各自的照片淡入淡出.

"製作影片" 對話框所顯示的影片全長, 為設定的長度加上選取的各張照片的時間, 進位至整秒. 長度的設定, 照片的選取或描述改變時更新.

### <a id="sec-5-12-2"></a>5.12.2 視角

`VideoCameraPlanner` 在繪製之前決定每一格的視角. 視角由方位 (鏡頭朝向的水平方向), 俯角, 鏡頭距離與兩個點組成. 鏡頭位於**基準點**的後上方, 與基準點相距鏡頭距離, 高低角為俯角; 鏡頭朝向**注視點**. 垂直視野為 38 度. 以下的高度皆為放大後的高度 ([§5.12.3](#sec-5-12-3)).

**鏡頭距離**在一部影片的推進段中固定, 依錄製軌跡決定, 使長短不同的軌跡在畫面上移動的快慢相近. 它不隨影片的長度改變, 否則影片越長鏡頭越近, 移動看起來不會變慢:

- 一律假設以 30 秒推進全程, 推進的位置以標準差 0.35 秒的高斯視窗平滑, 取其水平速度的第 90 百分位.
- 鏡頭距離為該速度乘以 4.6 秒, 不小於 700 m.

**行進方向**由推進的位置以標準差 1 秒的高斯視窗平滑後, 取前後各 0.5 秒的連線方向, 再以同樣的視窗平滑. 基準點與注視點依行進方向偏移, 使位置的前方留有較多的畫面:

- 基準點為以標準差 0.35 秒平滑後的推進位置, 沿與鏡頭方位垂直的水平方向, 往行進方向的一側偏移鏡頭距離的 7% 乘以夾角的正弦. 夾角為行進方向與鏡頭方位之間的角度.
- 注視點為基準點沿鏡頭方位偏移鏡頭距離的 14.6% 乘以夾角的餘弦. 鏡頭跟在後方時注視點在前, 鏡頭由前方回看時注視點在後.

**推進段的方位與俯角**以動態規劃選出, 使整段推進的代價總和最小. 每 0.2 秒為一步, 每一步的候選為 72 個方位 (每 5 度一個) 與 34.6, 42, 50, 58, 66, 74 度六級俯角的組合. 每個候選的代價為[表 5-5](#tab-5-5) 各項的總和.

> <a id="tab-5-5"></a><small>表 5-5. 視角候選的代價</small>

| 項&#8288;目&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 代價 | 目的 |
|:---|:---|:---|
| 看不到位置或前方的路線 | 依[表 5-6](#tab-5-6) 的取樣點, 看不到的各點的代價相加 | 位置與接下來的路線看得見 (PES §10.4) |
| 路線被壓縮 | 8 x max(0, 0.7 - 壓縮比) / 0.7. 壓縮比為前方 1.5 秒的路線在畫面上的長度, 除以正對它觀看時應有的長度 | 視線與路線接近平行時, 路線不擠成一小段 |
| 坡面側對鏡頭 | 20 x 平均值 / 0.7. 平均值為前方 2 秒內每 1/3 秒一點的 max(0, 0.7 - 坡面朝向) 的平均. 坡面朝向為坡面的單位法向量與該點指向鏡頭的單位向量的內積 | 陡下坡時由側面或前方回看坡面, 看得清路線的走向 (PES §10.4) |
| 偏離行進方向 | 1.5 x (1 - 0.7 x 下坡程度) x (1 - 方位與行進方向夾角的餘弦). 下坡程度為前方 1 秒的平均坡度 (高差除以水平距離, 高度不放大) 除以 0.25, 限制在 0 至 1 之間, 再以標準差 0.5 秒的高斯視窗平滑; 上坡與平路為 0 | 平路與上坡時鏡頭跟在後方, 下坡時可以離開後方 |
| 俯角過大 | 0.6 x (q + 0.3 x q 的平方), q 為俯角的級數, 34.6 度為 0, 74 度為 5 | 保留地形的起伏. 沒有這一項時, 鏡頭會以抬高滿足前三項, 畫面近似平面的地圖 |
| 轉動 | 0.12 x 方位改變級數的平方, 加 0.15 x 俯角改變級數的平方. 相鄰兩步的方位至多改變 2 級 (10 度), 俯角至多改變 1 級 | 轉動平順, 不超過每秒 50 度 |

坡面的法向量以該點東西與南北兩側各 45 m 的高差計算, 濾除細小的起伏. 選出的方位與俯角在各步之間以直線內插, 再以標準差 0.35 秒的高斯視窗平滑.

> <a id="tab-5-6"></a><small>表 5-6. 可見的取樣點與代價</small>

| 取樣點 (相對於該步, 以格為單位, 30 格為 1 秒) | 每一點的代價 |
|---|---|
| -4 | 3 |
| -2 | 5 |
| 0 | 6 |
| 2, 4, 7, 9, 11, 14, 16, 19, 21, 23, 26, 28, 31, 33 | 4 |
| 36 | 3 |
| 41 | 2 |
| 47 | 1.5 |
| 53, 60 | 1 |

取樣點不只落在每步的格數 (6 格) 的倍數上, 使兩步之間的低窪處也檢查得到. 取樣點符合下列兩項時為看得到:

- 在畫面內, 距左右兩邊至少 5%, 距上緣至少 3.5%, 距下緣至少 18%. 下緣的範圍避開推進中的文字.
- 從該點到鏡頭的視線不低於地形. 視線以 35 個點檢查, 接近路線的一端較密.

**片頭與片尾**的基準點與注視點為同一點, 俯角為 48 度. 方位比較每 15 度一個, 共 24 個方向, 每個方向以剛好容納整條錄製軌跡的鏡頭距離, 計算下列四項的乘積, 取最小者:

- 鏡頭距離. 距離越短, 軌跡在畫面上越大.
- 1 加 1.5 乘以被地形遮住的部分占錄製軌跡的比例.
- 1 加 (1 - 夾角的餘弦) / 2. 夾角為該方向與相接的推進段方位之間的角度.
- 1 加 0.15 乘以 (1 - 該方向與正北夾角的餘弦) / 2. 條件相近時由南往北看, 與地圖的方位習慣一致.

錄製軌跡在片頭與片尾的畫面上距左右兩邊各 110 像素. 片頭位於標題方塊下緣以下 130 像素至 1,500 像素之間, 片尾位於 410 像素至統計數據方塊上緣以上 50 像素之間. 片尾的上緣取 410 像素, 因為旗幟高於路線, 位於路線上端的旗幟由此不碰到指北針. 兩個方塊的高度隨名稱的行數改變, 範圍隨之調整.

**各段的銜接**以注視點, 方位, 俯角, 以及鏡頭與注視點的距離分別內插, 方位取較短的一側. 未採用鏡頭位置的直線內插, 鏡頭會越過注視點的正上方而突然翻轉. 片頭的視角在推進的前 1.8 秒內轉為推進的視角, 注視點在前 1.1 秒內完成移動, 使位置不離開畫面. 片尾的前 1.2 秒轉為片尾的視角.

高程資料無法讀取時, 地形為平面, 本節的規則照常適用, 視線不被地形遮住.

### <a id="sec-5-12-3"></a>5.12.3 地形與貼圖

3D 地形的高度為實際海拔的 1.5 倍, 使起伏容易辨識. 錄製軌跡, 推進的位置與視角的高度皆以放大後的高度計算; 畫面上顯示的海拔與統計數據仍為實際的數值.

3D 網面依下列規則建立:

- 範圍為錄製軌跡的外接矩形向外延伸 9 km 與鏡頭距離的 6 倍中的較大者.
- 網格的間距為 30 m, 以雙三次內插加密為 15 m. 30 m 的網格超過 900,000 點時不加密.
- 明暗所用的法向量以平滑後的高程計算, 因為高程以整數公尺儲存, 直接計算時平緩的坡面出現條紋. 平滑為 5 x 5 與 3 x 3 點的平均各一次, 網面的高度不平滑.

地表為三張地形圖貼圖, 由 `MapImageRenderer` 以 `TEXTURE` 繪製. 貼圖不含文字與圖示, 因為鏡頭會改變方向, 貼圖上的文字隨之傾斜或顛倒. 貼圖不含地形陰影, 因為明暗由 3D 地形產生. 三張的範圍與縮放如下, 縮放的基準 z 為 17 減去 log2 (鏡頭距離 / 1,093 m) 四捨五入後的值, 限制在 13 至 17 之間:

- **近景**, 範圍為外接矩形向外延伸鏡頭距離的 0.6 倍, 縮放為 z, 圖磚的邊長至多 512 像素.
- **中景**, 範圍為外接矩形向外延伸鏡頭距離的 2.2 倍, 縮放為 z, 圖磚的邊長至多 256 像素.
- **遠景**, 範圍與 3D 網面相同, 縮放為 z 減 2, 圖磚的邊長至多 256 像素.

圖磚的邊長由上限起每次減 16 像素, 直到貼圖的像素數不超過 16,777,216, 且長與寬皆不超過 8,192 與 `GL_MAX_TEXTURE_SIZE` 中的較小者. 決定的邊長在 192 像素以下時, 縮放減 1, 邊長加倍, 使等高線不過密. 三張依近景, 中景, 遠景的順序採用, 在每張的邊緣 4% 內漸變為下一張. 遠景以外為單一的淡綠色. 每張繪製後即上傳為紋理並釋放圖片, 記憶體中同時只有一張圖片.

明暗與天空依下列規則:

- 光線來自西北方 (方位 315 度), 高度 45 度.
- 地表的亮度為 1 加 0.5 乘以 (法向量與光線方向的內積 - 光線高度的正弦), 限制在 0.55 至 1.10 之間. 落在山影中的地表另降低 12%. 較強的明暗會使背光面的等高線與步道不易辨識.
- 天空為淺色的表面容器色. 地表隨距離漸變為天空的顏色, 混合的比例為 0.92 x (1 - exp(-(d / H) 的 1.6 次方)), d 為與鏡頭的距離, H 為 9 km 與鏡頭距離的 6.5 倍中的較大者.

地形圖貼圖無法繪製 (底圖或地圖樣式無法讀取) 時, 製作失敗, 錯誤為 `MAP_UNREADABLE`.

### <a id="sec-5-12-4"></a>5.12.4 路線, 旗幟, 指北針, 山頭與文字

錄製軌跡依下列規則畫出:

- 沿線每 5 m 取一點, 以標準差 10 m 的高斯視窗平滑水平位置, 高度取該處的地表加 5 m.
- 片頭畫出整條軌跡, 推進段與片尾畫出已走過的部分, 皆為錄製軌跡色, 寬 15 像素, 外圈為 4 像素的疊圖描邊色.
- 尚未走到的部分不畫出.
- 寬度隨距離改變, 乘以 1.19 x 鏡頭距離 / 該處與鏡頭的距離, 限制在 0.62 至 1.25 倍之間, 使鏡頭附近的軌跡不過寬, 遠處的不過細.
- 被地形遮住的部分以約 30% 不透明的同色畫出, 使整條軌跡的形狀完整.

推進的位置為白色實心圓點加錄製軌跡色外圈, 直徑 48 像素, 白色部分 30 像素, 畫在旗幟之上, 不被地形遮住. 它在片頭的最後 0.5 秒淡入, 片尾開始 0.5 秒後以 0.5 秒淡出.

起點旗與終點旗畫在錄製軌跡的起點與終點, 依下列規則:

- 位置圓圈外半徑 15 像素, 為錄製軌跡色; 內白半徑 9 像素.
- 旗桿由圓圈中心起高 92 像素, 寬 7 像素, 為錄製軌跡色, 兩側各有 2.5 像素的白邊.
- 旗面寬 62 像素, 高 44 像素, 上緣距圓圈中心 89 像素. 上下緣各為一段三次貝茲曲線, 兩個控制點位於寬度的三分之一與三分之二處, 分別向上與向下偏移 9 像素.
- 旗面的外緣先以 8 像素寬的白色描邊, 再畫 2.5 像素寬的疊圖黑邊線.
- 起點旗面為起點綠, 白色三角形高 24 像素, 尖端朝右; 底邊在旗面中點左側 9 像素, 尖端在中點右側 13 像素.
- 終點旗面為疊圖黑與白的方格, 4 欄 3 列, 旗桿側上角的方格為疊圖黑.
- 起點旗全程顯示. 終點旗於片頭顯示, 推進段不顯示, 片尾開始 0.5 秒後以 0.5 秒淡入, 與推進的位置圓點的淡出同時進行, 取代它.
- 旗幟位置上方 25 m 處至鏡頭的視線被地形遮住時, 整面旗以 45% 不透明度畫出.
- 兩面旗依畫面上的位置由高到低繪製, 較低者在上.

每面旗的方向在製作前決定, 整部影片不變. 決定時比較兩面旗朝向的四種組合, 取代價最小者. 代價為片頭與片尾兩個畫面中下列面積 (平方像素) 的總和, 再加組合的偏置:

- 兩面旗面互相重疊的面積.
- 每一面旗面蓋住另一面旗的位置圓圈的面積.
- 兩面旗面超出畫面的面積的 2 倍.

偏置在兩面皆朝右時為 0, 只有起點旗朝左時為 300, 只有終點旗朝左時為 301, 兩面皆朝左時為 600, 因此面積相近時偏向朝右, 起點與終點幾乎重合時起點旗朝左, 終點旗朝右. 計算所用的旗面範圍為旗桿向旗面方向 68 像素寬, 圓圈中心以上 34 至 102 像素; 位置圓圈以邊長 34 像素的正方形計.

指北針依下列規則畫出:

- 底圓的圓心位於 (958, 226), 半徑 70 像素, 為遮罩色, 60% 不透明.
- 指針由兩個三角形組成, 共用寬 30 像素的底邊, 底邊自圓心向白色一端偏 4 像素. 指北端的三角形為指北紅, 尖端距圓心 36 像素; 另一端為白色, 尖端距圓心 46 像素.
- 字母 "N" 為白色, 30 像素粗體, 中心位於指北端方向距圓心 52 像素處再向下 2 像素, 永遠正立.
- 指針自正上方順時針轉動的角度為 360 度減鏡頭的方位, 只依水平方位, 不計俯角造成的透視.
- 指北針全程繪製, 畫在文字方塊之上, 照片與其遮罩之下.

山頭取自 `PlaceIndex.places()` 中類別為 `summit` 且有海拔的地點, 依下列規則標示:

- 標示為山頭位置的三角形, 其上為名稱與海拔, 例如「大屯山 1092」. 顏色為疊圖黑, 描邊為疊圖描邊色. 文字永遠正立, 字高依與鏡頭的距離為 34, 29 或 25 像素, 分界為鏡頭距離的 2 倍與 3.7 倍.
- 同一格至多標示 7 個, 依優先值由大到小放置. 優先值為海拔除以 100 m, 減去 1.6 x 與鏡頭的距離 / 鏡頭距離; 前一格已標示者加 2, 使標示不反覆出現與消失.
- 與鏡頭的距離超過鏡頭距離的 6.4 倍加 3 km 者, 被地形遮住者, 超出畫面者, 以及與較優先的標示或下列避讓範圍重疊者不標示. 避讓範圍以畫面座標 (左, 上, 右, 下) 表示:
  - 推進的位置, 以它為中心邊長 80 像素的正方形.
  - 指北針, (870, 140, 1030, 300).
  - 起點旗與終點旗, 圓圈中心左右各 70 像素, 上 105 像素, 下 16 像素. 終點旗的範圍在片頭與片尾全段避讓.
  - 片頭與推進前 0.4 秒的標題, (60, 130, 1020, 440).
  - 片尾的統計數據, (60, 1130, 1020, 1862).
  - 後兩者為名稱一行且各項皆顯示時的值. 標題的下緣為標題方塊的下緣加 64 像素, 統計數據的上緣為統計卡片的上緣減 102 像素.
- 標示的出現與消失以 1/3 秒淡入淡出.

照片的描述見 [§5.12.1](#sec-5-12-1). 推進中的文字為白色, 放在 60% 不透明的遮罩色圓角方塊上. 片頭的標題與片尾的統計數據放在淺色的表面色方塊上. [§5.11](#sec-5-11) 的來源標示全部列於片尾的統計卡片, 推進段不顯示; 片頭的標題方塊只列地圖資料的來源. 三個方塊的位置與字級如下, 單位為像素:

- **標題方塊**, 左緣 70, 上緣 150, 寬 800, 高為 158 加名稱行數乘以 68, 圓角 42. 名稱 52 粗體, 行寬上限 720, 行高 68, 左緣 112, 第一行基線 232. 其下的日期 36, 基線距方塊下緣 78; 地圖資料的來源 24, 基線距方塊下緣 34. 沒有日期時, 高度減 50. 方塊在片頭顯示, 推進的前 0.4 秒淡出.
- **資訊方塊**, 左緣 60, 上緣 1690, 寬 960, 高 172, 圓角 36. 距離, 時刻與海拔三欄的中心在水平位置 220, 540 與 860, 某一欄不顯示時, 其餘各欄平均分配寬度. 項目名稱 32, 基線 1746; 數值 64 粗體, 單位 30, 基線 1824. 推進 0.3 秒起以 0.4 秒淡入, 片尾開始後 0.3 秒淡出. 照片顯示的期間隱藏, 依下列規則.
- **統計卡片**, 左緣 70, 寬 940, 上緣為 1288 減名稱行數乘以 56, 下緣 1862, 圓角 42. 名稱 42 粗體, 行寬上限 840, 行高 56, 左緣 120, 第一行基線距卡片上緣 72. 日期 30, 基線在名稱末行基線下 46. 五項統計排為三欄, 各欄左緣 120, 410 與 700; 第一列的項目名稱 27, 基線在名稱末行下 108, 數值 48 粗體主要色, 單位 26, 兩者基線再下 52; 第二列下移 104. 分隔線寬 840, 高 2, 上緣在名稱末行下 284. 來源標示 24, 左緣 120, 第一行基線在名稱末行下 324, 行距 35; 一項超過卡片的寬度時分為兩行, 接續行縮排. 沒有日期, 統計數據只有一列, 或來源標示的行數不同時, 其下的內容與卡片的上緣隨之移動, 下緣不變. 卡片在片尾開始 0.5 秒後以 0.5 秒淡入.

照片放大顯示的期間, 資訊方塊淡出, 照片縮回時淡入. 它的不透明度另乘以 1 減照片放大的程度, 放大與縮回因此各為 0.4 秒 ([§5.12.1](#sec-5-12-1)). 不論該張照片有沒有描述皆相同, 接連顯示數張照片的期間維持隱藏. 描述的下緣位於 1,800 像素, 落在資訊方塊的範圍之內, 而照片的底有 92% 不透明, 資訊方塊不隱藏時, 它的數字會隱約出現在描述之後.

### <a id="sec-5-12-5"></a>5.12.5 編碼與判定條件

視訊的編碼採 H.264 (`video/avc`), 因為它是各 App 皆能播放的 MP4 視訊格式, Android 的硬體編碼器皆支援.

本節的數值, 以及編碼的位元率, 依下列判定條件決定:

- 片頭與片尾的錄製軌跡全部在畫面內, 不被標題與統計數據遮住.
- 推進段的每一格, 推進的位置與前方 1 秒的錄製軌跡皆依 [§5.12.2](#sec-5-12-2) 看得到.
- 平均坡度 0.15 以上的下坡, 壓縮比與坡面朝向皆不低於 0.5.
- 推進段的鏡頭轉動不使位置離開畫面, 不突然翻轉.
- 地形圖貼圖在推進段的視角下不明顯模糊, 等高線與步道可以辨識.
- 山頭的標示不遮住推進的位置.
- 片頭與片尾的旗幟不碰到標題方塊與指北針.
- 鏡頭附近的錄製軌跡不過寬, 不遮住推進的位置附近的地形.
- 文字在任何地形與照片上可閱讀 (UX §7.2).
- 照片的描述完整顯示, 不蓋住照片, 後方沒有其他文字, 觀看者在描述消失之前能讀完它, 包括 60 個全形字的描述.
- 繪製與編碼所需的時間短於影片的長度, 螢幕關閉時亦能完成 (AD-15).
- 在 Pixel 10a 上, 螢幕關閉且不含照片時, 長度 30, 45 與 60 秒的影片, 自開始製作至完成分別不超過 45, 60 與 75 秒.

視角的條件以長度與形狀不同的錄製軌跡判定, 包括原路折返, 環形與單程的軌跡, 並涵蓋影片最短, 預設與最長三種長度.

## <a id="sec-5-13"></a>5.13 名稱的預填

名稱的字數, 重複的比對與允許的字元見 [§4.2.7](#sec-4-2-7). 各對話框的預填依下列規則:

- 新錄製的 "結束錄製" 對話框, 預填錄製暫存檔的 `name`, 即 `startedAt` 以手機的時區格式化為 `YYYY-MM-DD_HHMMSS`, 例如 `2026-12-25_081530`. 接續錄製預填原名.
- "匯入 GPX" 對話框依 [§4.4](#sec-4-4) 預填, 超過 50 字時取前 50 字.
- 輸入欄依 [§4.2.7](#sec-4-2-7) 的字數計算拒絕第 51 字之後的輸入; 貼上的文字超過時截斷至 50 字.

## <a id="sec-5-14"></a>5.14 動畫, 地圖的移動與框住路線

- 地圖的置中, 縮放與框住路線以 300 ms 的動畫移動, 速度曲線為 M3 的標準 (standard) 曲線, 控制點為 (0.2, 0) 與 (0, 1) (UX §3.9). 手機設定要求移除動畫時 (`Settings.Global.ANIMATOR_DURATION_SCALE` 為 0), 直接移到目的位置.
- 地圖的縮放為 5 至 22. 捏合以手指所在之處為中心縮放 (PES §4.1). 沒有其他以手勢縮放的方式, 因此單擊在手指放開時立即通知, 不等待第二次點擊.
- 錄製中的圓點以 2 秒為週期, 在 100% 與 40% 不透明之間緩慢變化. 手機設定要求移除動畫時維持 100%.
- 框住路線時, 路線的外接矩形放進地圖的可見區域 (扣除卡片, 面板, 按鍵列與 banner 所佔的部分), 上下各留 48 dp, 左右各留 72 dp, 使路線的末端不被兩側的按鍵蓋住. 橫式時右下的角落按鍵分為兩欄以上者, 右側另扣除增加的欄寬. 終點右側另留出總距離的寬度 (以 "00.0 km" 計算), 使它與右側的按鍵相隔 4 dp. 縮放取放得下的最大縮放, 但不大於 17, 使很短的路線不被放大到看不出周圍的地形.
- `MapScreenState` 保留因開啟卡片而框住的路線或置中的點, 直到使用者移動地圖, 按下定位鍵, 錄製中自動移到現在位置, 或該卡片收起. 保留期間畫面的尺寸改變時 (例如旋轉), 依新的可見區域重新移動 (PES §11.2). 移動或畫面的尺寸改變後 1 秒內, 卡片與 banner 的高度才確定, 這段期間可見區域改變時同樣重新移動. 其他時候 banner 出現或消失時, 地圖不移動.
- 選擇座標的結果時, 比例尺小於 1:25,000 即放大到 1:25,000 (PES §4.5), 依 [§5.8](#sec-5-8) 換算縮放.
- 自檔案管理畫面或路線清單開啟, 以及匯入的路線須框住. 在地圖上點選路線, 或由 "選擇路線" 對話框選擇時, 路線已在畫面上, 地圖不移動.
- 台灣本島全圖 (PES §4.1) 的範圍為北緯 21.89 至 25.31 度, 東經 120.03 至 122.01 度, 依框住路線的規則放入可見區域, 四周各留 48 dp.
- 長按的點與辨識到的符號, 只在被卡片遮住或看不到時, 才把地圖移到能看見它的位置. 其餘情形地圖不移動, 使手指所指之處維持不變.
- 行進方向朝上時, 地圖的角度與朝向相差 2 度以上才旋轉, 使手機靜止時地圖不晃動.

定位鍵依下列規則移動地圖 (PES 表 4-2):

- 地圖檢視的中央為移動的目的位置. 直式的卡片或面板的上緣, 或橫式的卡片的右緣, 蓋過中央或距中央不足 32 dp 時, 改以地圖未被遮住的部分的中央為目的位置. 規劃路線的編輯與量測中一律為地圖檢視的中央, 即準心的位置.
- 按下時沒有定位者, `MapScreenState` 記住待移動, 收到第一個定位時移動一次. 沒有按下定位鍵時, 啟動後的第一個定位不移動地圖. 使用者移動或縮放地圖, 開啟路線, 選擇搜尋結果, 或進入其他模式時, 取消待移動.
- 待移動只接受尚未過舊的定位.

錄製中地圖的移動 (PES 表 4-3), 由 `MapScreenState` 在收到定位, 地圖檢視的尺寸改變, 以及地圖畫面重新可見時判定. 判定只在錄製中的地圖狀態進行, 手勢與動畫進行期間不判定. 開始或繼續錄製時, 地圖先移到現在位置一次, 並清除先前記住的判定. `MapScreenState` 為此記住上次判定時的下列三項:

- 地圖的位置, 縮放與角度.
- 是否看得到現在位置. 看不到時, 同時視為在邊緣附近. 可見的範圍為地圖檢視扣除按鍵列的部分, 按鍵隱藏時為整個地圖檢視. 卡片與面板不扣除, 使開啟或收起卡片時地圖不移動.
- 地圖移動後, 現在位置是否即在邊緣附近. 距可見範圍的邊緣不足其寬度或高度的 15% 為邊緣附近.

每次判定依序如下:

1. 地圖的位置, 縮放或角度與記住的不同時, 表示使用者或其他操作移動了地圖. 只重新記住三項, 不移動地圖.
2. 相同, 而先前看得到現在位置時, 現在位置已不在可見範圍內, 或已在邊緣附近而地圖移動後不在邊緣附近者, 把它移到定位鍵的目的位置.
3. 其餘情形不移動. 現在位置進入可見範圍時, 記為看得到; 離開邊緣附近時, 清除邊緣附近的記錄.

由判定, 定位鍵, 或行進方向朝上的旋轉造成的移動, 完成後一併更新記住的三項, 不視為使用者移動了地圖.

行進方向朝上時, 在地圖狀態中且現在位置在可見範圍內, 地圖以現在位置標記為軸心旋轉, 標記在畫面上的位置不變 (PES 表 4-4). 旋轉同樣以 300 ms 的動畫進行. 切換為北方朝上時, 看得到現在位置則以它為軸心, 否則以地圖檢視的中央為軸心, 轉回北方.

## <a id="sec-5-15"></a>5.15 日期, 時刻, 數字與版本的寫法

畫面, 圖片, 影片與通知上的日期與時刻一律依手機設定的時區, 寫法如下:

- 日期為 `YYYY-MM-DD`, 時刻為 24 小時制的 `HH:MM`, 同時寫日期與時刻時為 `YYYY-MM-DD HH:MM`.
- 剖面圖游標資訊中的錄製時刻為 `HH:MM:SS`, 因為相鄰的點只相隔數秒 (PES §11.9).
- 總時間, 經過時間與其他時間長度為 "時:分:秒", 時不補零, 不足一秒的部分捨去. 剖面圖的橫軸例外, 為 "時:分" ([§5.10](#sec-5-10)).

"關於" 對話框的 Jiudge 版本為 "版本號+提交識別碼", 例如 `0.14.0+a1b2c3d`. 由含未提交修改的原始碼建置者, 於其後加上 `-dirty`. 地圖版本為 `vYYYY.MM.DD` (PES §3.1).

數字的寫法如下:

- 距離四捨五入至整數公尺後未滿 1,000 m 時以公尺顯示, 其餘以公里顯示, 小數 2 位. 地圖與圖片上終點旁的總距離, 以及影片中的距離, 一律以公里顯示, 小數 1 位.
- 速度以每小時公里顯示, 小數 1 位. 海拔, 爬升, 下降與定位的精度以公尺顯示, 取整數.
- 沒有資料的數值顯示 "--".

# <a id="sec-6"></a>6. 畫面的實作

本章規定各畫面的資料從何而來, 狀態保存於何處與何時還原, 畫面之間的切換, 以及畫面的排列. 各畫面的外觀與名稱依 UX 規格書, 本章不重述. 各畫面的資料來源見 [§6.1](#sec-6-1), 狀態的保存與還原見 [§6.2](#sec-6-2), 畫面堆疊見 [§6.3](#sec-6-3), 外部 GPX 檔的延後見 [§6.4](#sec-6-4), 進入地圖畫面時的對話框順序見 [§6.5](#sec-6-5), 螢幕與畫面方向見 [§6.6](#sec-6-6), M3 元件庫須另行設定之處見 [§6.7](#sec-6-7), 狀態持有者之間的呼叫見 [§6.8](#sec-6-8), 訊息的文字與顯示的時間見 [§6.9](#sec-6-9), 地圖畫面的狀態與事件見 [§6.10](#sec-6-10), 操作的流程見 [§6.11](#sec-6-11), 各畫面的排列見 [§6.12](#sec-6-12).

## <a id="sec-6-1"></a>6.1 各畫面的資料來源

各畫面的資料來源與更新時機如[表 6-1](#tab-6-1). 狀態持有者在背景執行緒讀取檔案與計算, 完成後以可觀察的狀態交給畫面.

> <a id="tab-6-1"></a><small>表 6-1. 各畫面的資料來源</small>

| 畫&#8288;面&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 狀態持有者 | 資料來源 | 更新時機 |
|:---|:---|:---|:---|
| 下載畫面 | `DownloadScreenState` | `DownloadStatus.install` 與 `check`, `MapDataManifest` | 進入畫面時以 `measure` 取得大小; 之後隨 `DownloadStatus` 更新 |
| 地圖畫面 | `MapScreenState`, `OpenedPaths`, `PlanEditor` | 地圖檢視, `OpenedPaths` 讀取的路線, `RecordingStatus`, `GpsSource`, `HeadingProvider`, `PlaceIndex.state`, `DownloadStatus.update`, `VideoStatus`, `MapDataManifest.pending`, `PhotoLookup` | 定位與共享狀態隨其改變; 已開啟的路線在開啟, 關閉, 改名, 刪除與儲存時重新讀取 |
| 檔案管理畫面 | `FileManagerState` | `PathStore.scan` 與摘要快取 ([§2.9](#sec-2-9)), `RecordingStatus.sourceFile` | 每次開啟時重新掃描 (AD-5); 改名, 刪除與操作失敗後以快取重新掃描 |
| 統計畫面 | `StatsScreenState` | 開啟時的路線內容 (檔案, 編輯中的內容或 `RecordingStatus.parts` 的快照), `TraceStatsCalculator`, `ProfilePlaces` | 開啟時計算一次; 之後只在移除或復原地點時重算剖面圖上的地點 (PES §8). 每次寫入前先重新讀取路線檔案 |
| 照片檢視畫面 | `PhotoViewerState` | 畫面堆疊的項目所記錄的照片, 只保留 `PhotoLookup` 在相簿中找到者, 依拍攝時刻排序. 照片檔由 `PhotoReader` 讀取 | 開啟時, 以及 `PhotoLookup` 的結果改變時, 例如移除照片或編輯描述後 |
| 狀態檢查畫面 | `PreflightState` | `PermissionCoordinator`, `GpsSource.serviceEnabled`, `MapDataManifest`, `MapUpdateState` | 開啟時與主 Activity 每次進入 `onResume` 時; 地圖版本於檢查完成後與套用後更新, 更新期間隨 `DownloadStatus.update` 顯示進度 |

地圖更新的對話框於更新進行中開啟時不進行檢查 (PES §3.3), 因此更新失敗或取消時隨之關閉, 不停留在檢查中. 按下套用時同樣關閉.

檔案管理畫面依下列規則顯示清單:

- 搜尋忽略關鍵字前後的空白, 不分大小寫. 依日期由新到舊排列, 時刻相同時依名稱排列.
- 變更分頁, 排序或關鍵字時, 清單回到頂端. 清單停在頂端時重新掃描, 之後仍停在頂端, 使新加入的檔案立即可見.
- 自統計畫面返回時保留關鍵字與捲動的位置; 離開檔案管理畫面後捨棄關鍵字.

統計畫面依下列規則處理地點與數值:

- 地點的移除與復原依操作的順序寫入. 畫面關閉後寫入照常完成, 限時訊息的 "復原" 仍有效.
- `TimeStats.totalMs` 為 0, 或高程資料無法讀取而不顯示剖面圖時, `StatsScreenState` 使橫軸的 "時間" 停用 (PES §8.3), 並以距離為橫軸. 設定項 `stats_axis` 不變.
- 編輯中與尚未儲存的內容不能移除地點.
- `TimeRecord` 為 `PARTIAL` 或 `REVERSED` 時, "距離與高程" 卡片之後顯示[表 6-3](#tab-6-3) 的對應文字.
- 寫入失敗的對話框不隨統計畫面關閉.
- "無法計算統計資料" 的對話框關閉後, 統計畫面關閉.
- 靜止時間為畫面上顯示的總時間減移動時間, 高低差為顯示的最高海拔減最低海拔, 使畫面上的數值相加相符.

## <a id="sec-6-2"></a>6.2 狀態的保存與還原

畫面旋轉, 螢幕尺寸與深淺色的改變不重建主 Activity (AD-16), 畫面的一切狀態因此維持, 不需保存與還原 (PES §11.2). 地圖的位置在卡片框住路線時例外, 見 [§5.14](#sec-5-14). 主 Activity 在 `AndroidManifest.xml` 以 `android:configChanges` 宣告自行處理 `orientation`, `screenSize`, `smallestScreenSize`, `screenLayout`, `uiMode`, `density`, `fontScale`, `locale`, `layoutDirection`, `keyboard`, `keyboardHidden`.

行程終止後重新啟動, 或主 Activity 被系統銷毀後重建時, 狀態持有者重新建立, 只還原 PES 明定保存的項目. 還原的項目與來源如下:

- 地圖的位置, 縮放與方向的模式, 坡度, 步道在上, 里程與照片開關, 檔案管理畫面的分頁與排序, 統計畫面的橫軸, 設定對話框的兩項, 皆取自設定項 ([§2.7](#sec-2-7)).
- 已開啟的路線取自已開啟路線的清單 ([§2.8](#sec-2-8)).
- 規劃路線的編輯取自規劃草稿, 經 "未儲存的規劃" 對話框 ([§2.3](#sec-2-3)).
- 錄製取自錄製暫存檔, 經 "未儲存的錄製" 對話框 ([§2.2](#sec-2-2)). 行程仍在執行而主 Activity 重建時, 錄製服務的狀態不受影響, 主 Activity 直接訂閱 `RecordingStatus`, 不顯示對話框 ([表 7-2](#tab-7-2)).
- 待匯入的 GPX 檔取自 [§2.12](#sec-2-12) 的副本.

其餘狀態, 包括開啟中的對話框, 卡片, 面板, 輸入的內容, 量測, 搜尋的關鍵字, 按鍵的隱藏, 是否看得到現在位置的判定 ([§5.14](#sec-5-14)) 與目前的畫面, 不保存, 重新啟動後回到地圖畫面的地圖狀態. 主 Activity 在錄製中重建時, 地圖把現在位置移到畫面中央一次 (PES 表 4-3). 已暫停時重建則不移動 (PES §9.4). 這些狀態不跨行程保存, 因為 PES 只規定它們在旋轉時維持 (PES §11.2), 量測在 Jiudge 被結束時不保留 (PES §5.3).

## <a id="sec-6-3"></a>6.3 畫面堆疊

`ScreenNavigator` 以堆疊記錄畫面. 堆疊的底為下載畫面或地圖畫面, 其上可以依序放置檔案管理畫面, 統計畫面, 照片檢視畫面與狀態檢查畫面. 各畫面的前往與離開如[表 6-4](#tab-6-4), 切換如[圖 6-1](#fig-6-1). 圖中的方框代表畫面, 菱形代表判斷, 圓形代表起點與終點, 圓角框代表 Jiudge 以外的來源. 線代表造成切換的操作或事件, 箭頭指向切換後的畫面.

> <a id="fig-6-1"></a><small>圖 6-1. 畫面的切換</small>

```mermaid
flowchart LR
    s0((啟動))
    chk{地圖資料是否齊全}
    dl[下載畫面]
    pf[狀態檢查畫面]
    mapscr[地圖畫面]
    gpx([其他 App 的<br/>GPX 檔])
    ph[照片檢視畫面]
    s9((離開 Jiudge))
    fm[檔案管理畫面]
    st[統計畫面]
    gpx -- 開啟或分享 --> mapscr
    dl -- 首次下載完成 --> pf
    mapscr -- 主選單的狀態檢查 --> pf
    pf -- 關閉鍵, 返回鍵 --> mapscr
    mapscr -- 點選照片標記 --> ph
    ph -- 關閉鍵, 返回鍵,<br/>移除最後一張照片 --> mapscr
    mapscr -- 返回鍵 --> s9
    s0 --> chk
    chk -- 不齊全 --> dl
    chk -- 齊全 --> mapscr
    dl -- 補下載完成 --> mapscr
    mapscr -- 檔案鍵 --> fm
    fm -- 關閉鍵, 返回鍵,<br/>開啟或匯入路線,<br/>開始接續錄製 --> mapscr
    fm -- 更多選單的統計 --> st
    st -- 自檔案管理畫面開啟時,<br/>關閉鍵或返回鍵 --> fm
    st -- 自地圖畫面開啟時,<br/>關閉鍵或返回鍵 --> mapscr
    mapscr -- 路線卡, 錄製面板<br/>或編輯中的統計 --> st
```

> <a id="tab-6-4"></a><small>表 6-4. 畫面的前往與離開</small>

| 畫&#8288;面&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 前往的方式 | 離開的方式 |
|:---|:---|:---|
| 下載畫面 | 啟動時任一項地圖資料不齊全 ([§2.4](#sec-2-4)) | 下載完成後自動進入狀態檢查畫面或地圖畫面 |
| 地圖畫面 | 地圖資料齊全時啟動 | 按返回鍵離開 Jiudge ([表 6-5](#tab-6-5)) |
| 檔案管理畫面 | 地圖畫面的 "檔案" | 關閉鍵或返回鍵. 開啟或匯入路線, 或開始接續錄製時自動關閉 |
| 統計畫面 | 檔案管理畫面 "更多" 選單的 "統計", 以及地圖畫面的路線卡, 錄製面板與編輯中的 "統計" | 關閉鍵或返回鍵, 回到開啟它的畫面 |
| 照片檢視畫面 | 點選地圖上的照片標記 | 關閉鍵或返回鍵. 所點選的標記代表的照片全部移除時自動關閉 |
| 狀態檢查畫面 | 首次下載完成後自動開啟, 以及主選單的 "狀態檢查" | 關閉鍵或返回鍵 |

切換另依下列規則:

- 開啟畫面時推入堆疊, 關閉鍵與返回鍵彈出最上層, 回到開啟它的畫面. 統計畫面因此自檔案管理畫面開啟時回到檔案管理畫面, 自地圖畫面開啟時回到地圖畫面.
- 統計畫面的項目記錄統計的對象 (路線指稱, 編輯中的內容, 或本次錄製的快照); 照片檢視畫面的項目記錄路線指稱 (或本次錄製), 所點選的標記代表的照片與目前的照片, 照片以 `PhotoKey` 記錄.
- 自檔案管理畫面開啟或匯入路線, 以及其他 App 傳來 GPX 檔時, 彈出到地圖畫面 (PES §11.1). 自檔案管理畫面接續錄製時, 於錄製的狀態轉為錄製中之後彈出; 使用者不授予權限或開始失敗時, 停留在檔案管理畫面.
- 下載畫面完成首次下載時, 以地圖畫面取代堆疊的底, 再依 `preflight_auto_shown` ([§2.7](#sec-2-7)) 推入狀態檢查畫面. 首次下載在主 Activity 結束之後才完成時, 於下次啟動時依相同的規則推入.
- 照片檢視畫面中, 所點選的標記代表的照片全部移除時, 彈出該畫面.
- 堆疊只有地圖畫面時, 返回鍵依[表 6-5](#tab-6-5) 處理, 最後由 `MainActivity` 移到背景.
- 地圖畫面之上有其他畫面時, 地圖畫面保留在下方而不移除, 使返回時地圖, 卡片與位置皆不變. 這段期間地圖畫面停止要求定位與朝向, 且不接受觸控.

## <a id="sec-6-4"></a>6.4 外部 GPX 檔的延後

`ImportCoordinator` 依下列規則決定何時處理其他 App 開啟或分享的 GPX 檔 (PES §6.4, §11.1):

1. 收到時, 目前在檔案管理, 統計, 照片檢視或狀態檢查畫面者, 先彈出到地圖畫面.
2. 主 Activity 建立後尚未進入地圖畫面, 目前不在地圖畫面, 地圖畫面有對話框, 路線計算中, 或沒有所有檔案存取權時 (編輯中除外), 先依 [§2.12](#sec-2-12) 把內容複製為待匯入的副本, 等到可以匯入時繼續. 下載畫面時另以限時訊息告知 ([表 6-3](#tab-6-3)). 首次下載完成後推入狀態檢查畫面時, 待它關閉後匯入.
3. 規劃路線的編輯中, 不匯入, 以限時訊息告知 ([表 6-3](#tab-6-3)), 並刪除副本.
4. 量測或符號說明模式中, 先結束該狀態回到地圖狀態, 再匯入.
5. 沒有所有檔案存取權時要求授予; 使用者不授予時不匯入, 並刪除副本.
6. 其餘情形讀取並解析, 再顯示 "匯入 GPX" 對話框 ([表 6-9](#tab-6-9)), 種類的可選項依 [§4.4](#sec-4-4). 讀取期間顯示進度, 按返回鍵取消匯入.

檔案管理畫面的檔案挑選器選取的檔案, 取得檔案存取權後直接讀取, 不彈出畫面; 使用者按 "匯入" 並儲存完成後才回到地圖畫面. 匯入完成後在地圖上開啟該路線, 開啟失敗時顯示 "無法開啟" 的對話框.

等待中或讀取中再收到新的檔案時, 新的取代舊的. 行程在等待中被結束時, 副本保留, 下次進入地圖畫面時依 [§6.5](#sec-6-5) 的順序處理.

## <a id="sec-6-5"></a>6.5 進入地圖畫面時的對話框與訊息

`LaunchCoordinator` 在主 Activity 每次建立後第一次進入地圖畫面時, 依下列順序一次顯示一項, 前一項處理完 (對話框關閉) 才顯示下一項 (PES §5.2, §9.4):

1. "未儲存的錄製" 對話框, 錄製服務恢復為已暫停時 (`RecordingStatus.recovered` 不為 `null`). 錄製暫存檔無法讀取時 (`RecordingStatus.isJournalBroken`) 改為限時訊息.
2. "未儲存的規劃" 對話框, 規劃草稿存在且可讀取時; 草稿無法讀取時改為限時訊息.
3. 待匯入的 GPX 檔, 依 [§6.4](#sec-6-4) 匯入.
4. 影片製作的結果, `video_result` 不為空時 ([§2.11](#sec-2-11)).

第 1 項只在最上層為地圖畫面, 且沒有其他對話框時顯示. 由它開啟的 "結束錄製" 對話框與儲存失敗的告知皆關閉後, 才視為處理完. 已開啟路線的恢復須等錄製的恢復檢查完成 (`RecordingStatus.recoveryChecked`), 使接續錄製中的原檔不顯示在地圖上.

第 2 項在路網資料無法讀取時保留草稿. 地圖資料清單的世代編號改變後, 下次回到地圖畫面時再次詢問.

命令的一次性結果 ([§4.1](#sec-4-1)) 於主 Activity 每次進入 `onStart` 時呈現, 不限於此時, 例如主 Activity 不在螢幕上時儲存失敗, 回到螢幕時顯示 "儲存失敗" 的對話框. 名稱重複以外的儲存失敗, 其對話框取代 "結束錄製" 的對話框, 關閉後回到 "結束錄製", 並保留輸入的名稱. "不儲存" 的確認亦同, 使畫面上只有一個對話框.

使用者由錄製的通知繼續錄製時, `ScreenNavigator` 先彈出到地圖畫面, 再要求權限.

影片製作完成或失敗時, `VideoService` 發出通知, 並把結果寫入偏好設定的 `video_result` ([§2.11](#sec-2-11)). 主 Activity 在螢幕上時立即呈現, 否則於下次 `onStart` 時呈現, 呈現後清空. 使用者點選完成的通知時, 開啟影片所在的資料夾 ([§4.3.1](#sec-4-3-1)), 只清空而不再顯示限時訊息. 結果存於偏好設定, 因此行程在使用者回來之前被系統結束時仍可呈現. 製作途中行程被結束者, 由 `ProcessStartup` 於下次行程啟動時寫入失敗的結果, 同樣依上述時機呈現, 不另發通知.

## <a id="sec-6-6"></a>6.6 螢幕與畫面方向

- 錄製的狀態為錄製中, `keep_screen_on` 為 `true`, 且主 Activity 在 `onResume` 至 `onPause` 之間時, 主 Activity 的視窗加上 `FLAG_KEEP_SCREEN_ON`; 任一條件不成立時移除 (PES §9.2).
- 畫面方向依 `screen_orientation` 以 `Activity.setRequestedOrientation` 設定. `auto` 為 `SCREEN_ORIENTATION_UNSPECIFIED` (依手機的自動旋轉設定), `portrait` 為 `SCREEN_ORIENTATION_PORTRAIT`, `landscape` 為 `SCREEN_ORIENTATION_LANDSCAPE`.

## <a id="sec-6-7"></a>6.7 M3 元件庫須另行設定之處

M3 元件庫為 Jetpack Compose 的 `material3`, 版本由 Compose BOM 決定, 須為 UX 規格書指定的 1.3 版. 下列各處不使用元件的預設值, 依 UX 規格書另行設定或自訂:

- 配色以 UX 規格書表 3-1 的色值建立淺色與深色兩組 `ColorScheme`, 依手機的深色模式選用, 不使用 Android 12 以上的動態配色. UX 規格書表 3-2 的延伸色彩角色 (例如錄製色, 警示色) 不在 `ColorScheme` 之中, 以一個 `CompositionLocal` 提供淺色與深色兩組值. 疊圖與坡度的色值 (UX 表 3-3, 表 3-4) 為固定值, 由 `PathPainter` 與 `ProfileChartPainter` 直接使用.
- 地圖上的角落按鍵為小型浮動操作按鍵, 底色於開啟時設為主要容器色, 關閉時設為高表面容器色; 點選範圍以 `Modifier.minimumInteractiveComponentSize` 擴大到 48 dp (UX §4.10).
- 按鍵列的外觀比照導覽列項目, 以自訂的元件組成. 不使用 `NavigationBarItem`, 因為它的文字放不下時不能分為兩行 (UX §4.11). 列高至少 80 dp, 橫式至少 56 dp, 文字較高時隨之增加, 每鍵寬至少 48 dp, 相鄰的文字相距 8 dp. 文字放不下時平均斷為兩行, 仍放不下時按鍵分為兩列, 第一列取較少的一半; 只有兩個按鍵時不分列. 按鍵列先取得高度, 卡片與面板只使用其餘的空間.
- 地圖上的角落按鍵為 40 dp, 與畫面邊緣相距 4 dp. 橫式時, 左側按鍵的一欄寬 52 dp, banner 與卡片放在它的右側. banner, 卡片與資訊列的右側留出右下角落按鍵的實際寬度, 按鍵分為兩欄以上時隨之增加.
- 停用的按鍵與按鍵文字為 38% 不透明.
- 沒有另行規定之處, 元件之間相距 8 dp 或 16 dp, 內容與畫面邊緣相距 16 dp (UX §3.7). 卡片與面板的內距為左右與上方 16 dp, 下方 8 dp, 內容與其下的按鍵相距 8 dp.
- 地圖上方的 banner 最寬 480 dp. 全部 banner 的總高度以地圖檢視的 40% 為上限, 橫式且沒有卡片時以按鍵列以上的高度為上限, 超過時在該範圍內捲動. 編輯與量測中依下一條.
- 數則 banner 同時存在時, 由上而下依序為錯誤, 警示與資訊. 等級相同時依 UX 表 4-4 的順序.
- 編輯與量測中, banner 與總距離及爬升的資訊列只使用準心以上的空間, 與準心的中央至少相距 32 dp, 使準心不被遮住. banner 至少保留 72 dp 高, 兩者放不下時各自捲動. 橫式放不下時兩者並排, banner 至少 200 dp 寬.
- 資訊列在直式時位於 banner 之下 4 dp, 置中, 兩側各留 52 dp; 橫式時位於左側按鍵的右側, 上緣 8 dp.
- banner, 錄製狀態列與小型標示在 M3 1.3 沒有對應元件, 依 UX §4.4 與 §4.7 以 `Surface` 自行組成.
- banner 的最小高度為 48 dp, 陰影 3 dp. 左右內距 16 dp, 尾端有按鍵或箭頭時該側為 8 dp; 文字的上下內距 12 dp, 元素間距 8 dp, 進度條下方 12 dp.
- 下載畫面在寬度大於高度且至少 560 dp 時分為兩欄, 內容最寬 920 dp, 欄距 32 dp; 其餘為單欄, 最寬 480 dp. 按鍵的高度至少 56 dp, 項目的列高至少 48 dp. 查詢下載量期間, 按鍵的位置顯示轉圈的進度指示. 空間不足與失敗的說明排在各項目之前, 使高度不足時仍看得到.
- 狀態檢查畫面的內容最寬 640 dp, 列高至少 64 dp. 高度不足 500 dp 時不顯示分組的標題, 使橫式的畫面容得下較多項目. 地圖更新期間, 地圖版本一列的文字下方 8 dp 處顯示進度條; 更新開始時畫面捲動到這一列, 使進度完整顯示.
- 限時訊息與對話框的內文依 UX 表 3-5 為內文大, 其餘外觀為 M3 預設. 限時訊息的外距為 12 dp.
- 對話框的標題與內文放在同一個可捲動的區域, 使字級最大時不截斷. 可以捲動時, 內容與按鍵之間顯示分隔線. 有三個按鍵時依序為第三鍵, 取消, 確認.
- 名稱的輸入欄在輸入法組字期間不套用字數的限制, 組字完成時才截短新輸入的部分 ([§5.13](#sec-5-13)). 鍵盤的完成鍵等同確認鍵. 儲存或改名進行中時, 確認與取消皆停用. 名稱重複時, 以輸入欄下方的輔助文字 (supporting text) 告知, 使用者修改名稱後消失. 還沒有錄到軌跡而不能儲存時, 原因顯示於同一處, 錄到足夠的點後消失; 兩者同時成立時顯示名稱重複.
- 路線計算中, 發起計算的按鍵改為轉圈的進度指示, 其餘按鍵停用. 進度指示置於 24 dp 的方框, 與圖示同大. 準心處另顯示直徑 18 dp 的進度指示.
- 統計畫面在寬度大於高度且至少 560 dp 時左右並列, 剖面圖佔寬度的 55%; 其餘為上下排列, 剖面圖佔標題以下高度的 50%. 高度低於 520 dp 時頂端應用程式列高 48 dp. 標題以下的高度不足 440 dp (直式) 或 180 dp (左右並列) 時整頁捲動.
- 統計數據的標題, 摘要與數值的最小寬度依序為 160, 60 與 90 dp, 隨字級放大, 放不下時換列. 圖面內的資訊方塊寬度依內容, 地點的名稱最寬 160 dp, 超過時換行. 圖面外的資訊方塊左右各留 8 dp, 上下各留 4 dp, 地點名稱的最小寬度為 96 dp, 隨字級放大. 關閉游標鍵的點選範圍為 48 x 48 dp. 排列見 [§6.12](#sec-6-12).
- 檔案管理畫面在高度低於 520 dp 時標題列高 48 dp, 資料夾的位置隨清單捲動. 寬度達 600 dp 時搜尋欄與排序並排, 內容最寬 720 dp. 列高至少 72 dp. 字級達 1.5 倍時排序不顯示前方的圖示. 掃描中或無法讀取資料夾時, 分頁不附數量.
- 卡片與面板的外觀比照非模態的標準底部表單, 以 `Surface` 組成, 底色為低表面容器色, 上方兩角的圓角 28 dp, 地圖照常可操作. 不使用 `BottomSheetScaffold`, 因為它會蓋住按鍵列.
- 卡片在直式時最高為地圖檢視的一半, 橫式時最寬 400 dp. 卡片不蓋住 banner, 可用的高度至少保留 120 dp. 內容放不下時捲動, 按鍵維持在下方, 內容與按鍵之間顯示分隔線; 可用的高度不足 220 dp 時, 按鍵與內容一起捲動.
- 地圖上的限時訊息, 右側留出右下角落按鍵的實際寬度, 一欄時為 52 dp. 留出後的寬度不足 240 dp 時, 只留出定位鍵所在的一欄. 橫式且有卡片時放在卡片的右側, 該處的寬度不足 240 dp 時改為蓋住卡片.
- 路線卡完整顯示名稱, 統計畫面亦同, 放不下時換行. 檔案管理畫面的清單, 路線清單與 "選擇路線" 對話框的名稱最多兩行 (UX §4.11). 種類的線段圖例 (UX §4.9) 為 24 x 14 dp, 包含描邊. 線段為種類顏色的單一實線, 水平置中, 長 24 dp, 寬 4 dp, 疊圖描邊的總寬為 6 dp, 上下各露出 1 dp.
- 路線卡的按鍵依序為 "統計", "編輯" 或 "接續錄製", "關閉" 與 "更多", 靠右排列. 不常用的操作與名稱較長的 "切換去回程" 收入 "更多" 選單. 一列放不下, 而省略圖示即放得下時, "更多" 以外的按鍵只顯示文字, 使卡片不因 "更多" 鍵而變高. 省略圖示仍放不下時, 圖示照常顯示, 按鍵換列. "更多" 鍵與選單的外觀和檔案管理畫面相同, 由 `ui` 的 `MoreMenu` 與 `MenuItem` 提供.
- 清單的列高依行數至少為 48, 56 與 64 dp. 符號的圖示在符號卡為 56 dp, 在候選清單為 40 dp, 內距 6 dp.
- 二度分帶座標的 E, N 與其數字之間使用不換行的空格, 一行放不下時在兩個數字之間換行. 複製的文字使用一般的空格.
- 地圖不隨深色模式改變 (UX 表 9-1 的 C20), 因此地圖畫面的狀態列圖示一律為深色.
- 地點搜尋的輸入欄與結果的外觀比照 M3 的搜尋檢視, 以 `Surface` 與 `TextField` 組成, 不使用在 M3 1.3 仍為實驗性 API 的 `SearchBar`. Android 10 以下以 `adjustResize` 取得鍵盤的高度, 使結果不被鍵盤蓋住. 螢幕高度不足 500 dp 時, 輸入欄放在關閉鍵的右側並取代標題, 使它不被鍵盤蓋住.
- 圖示依 UX §3.8 為 Material Symbols 的圓角樣式 (Apache License 2.0), 以 Android 的向量圖檔放入 `res/drawable`, 檔名為 `ms_{名稱}[_fill1][_20][_dark]`. `_dark` 為深色畫面使用的等級, 依 `JiudgeTheme` 提供的 "是否為深色畫面" 的值選用, 不直接讀取手機的深色模式. 畫面與通知的小圖示共用這些檔案. 本 App 不使用 `material-icons-extended` (另一套圖示 Material Icons).
- 坡度開關的圖示為 `ic_slope`, 在 24 x 24 的檢視框中以寬 2 的圓端線條繪製. 三角形的頂點為 (4.75, 20), (19.25, 20) 與 (19.25, 4.5). 弧線由 (13.35, 20) 到 (10.63, 13.72), 半徑 4.4, 向右上方鼓起 (UX §3.8).
- 步道在上開關的圖示為 `ic_trails_on_top`, 檢視框與端點同 `ic_slope`. 上方的虛線位於 y = 8, 寬 2, 三段依序為 x = 4 至 6.5, 10.75 至 13.25 與 17.5 至 20. 下方的實線位於 y = 15.5, 寬 4, 由 x = 5 至 19 (UX §3.8).
- 錄製狀態列位於按鍵列的左端. 每個按鍵的寬度比例為 1 時, 狀態列為 3.5 (直式) 或 4 (橫式). 按鍵因此窄於 48 dp 時, 狀態列獨佔按鍵之上的一列. 內距為水平 8 dp, 垂直 6 dp, 各項相距 8 dp, 行距 2 dp, 一行放不下時換行. 寬度不足 240 dp 時, 數字的字級降為標題小 (UX §4.11).
- 定位功能已關閉或定位訊號中斷時, 最後收到的精度已經過時, 錄製狀態只顯示 "定位中", 不顯示精度.
- 錄製狀態的小型標示顯示的狀態, 錄製中依序判定, 取第一個成立者, 即定位功能已關閉, 定位訊號中斷, 定位中, 錄製中; 其餘為已暫停. 無障礙名稱依 UX 表 8-1. 內距為水平 12 dp, 垂直 6 dp, 陰影 3 dp.
- 錄製面板的可用高度不足 220 dp 時, 按鍵排在內容之前, 使暫停與結束不必捲動即可按下.
- 右下的角落按鍵在高度不足時分為兩欄以上, 定位鍵維持在最右下. 角落按鍵的範圍至少保留 120 dp 高, 直式時不與左上的按鍵重疊, 橫式時不伸入狀態列.
- 照片標記的無障礙節點為 48 x 48 dp. 地圖移動期間不更新節點的位置.
- 照片檢視畫面一律為黑底, 狀態列與導覽列的圖示為淺色. 排列見 [§6.12](#sec-6-12). 以雙指縮放, 不支援雙擊放大.
- 路線卡與錄製面板的照片張數, 單位 "張" 的字級為數字的 80%, 使該項的基線與其他項對齊.
- 附按鍵的限時訊息, 按鍵的顏色為 M3 預設的反轉主要色; 失敗的對話框在頂端放錯誤圖示 (UX §4.6).
- "製作影片" 對話框的縮圖, 已選取者外框為 3 dp, 未選取者的照片不透明度為 40%. 核取方塊下方有 24 dp 見方的表面色襯底, 使它在任何照片上皆看得清楚. 排列見 [§6.12](#sec-6-12).
- "照片描述" 對話框的輸入欄最少一行, 最多顯示五行, 超過時在欄內捲動. 字數的上限與完成鍵的行為見 [§5.4.5](#sec-5-4-5).
- "搜尋照片" 對話框在搜尋期間, 發起搜尋的 "搜尋" 鍵改為轉圈的進度指示, 與路線計算的做法相同, 按鍵的寬度不變. 內文改為處理中的文字 ([表 6-3](#tab-6-3)), 並佔滿寬度, 使對話框的寬度不因文字更換而改變. 對話框的 `dismissOnBackPress` 與 `dismissOnClickOutside` 在這段期間為 `false`.
- "匯入" 標籤的外框為 1 dp.
- 動畫依 M3 的預設; 手機要求移除動畫時, 錄製中的圓點維持不透明 (UX §3.9).

## <a id="sec-6-8"></a>6.8 狀態持有者之間的呼叫

主 Activity 內的狀態持有者在下列事件發生時通知其他狀態持有者, 使地圖上的路線與檔案管理畫面一致. 通知以直接呼叫對方的函數進行, 呼叫的方向如[表 6-2](#tab-6-2), 與表 1-1 的依賴欄一致. `MapScreenState` 與 `ImportCoordinator` 互不引用. 地圖畫面的狀態, 任一畫面的對話框或路線計算的情形改變時, `MainActivity` 呼叫 `ImportCoordinator.setMapStatus` 告知. 匯入的路線與檔案管理畫面點選的路線皆經 `OpenedPaths.open` 開啟, `OpenedPaths.shown` 發出該路線, 由 `MapScreenState` 收集後框住它並顯示路線卡.

> <a id="tab-6-2"></a><small>表 6-2. 狀態持有者之間的呼叫</small>

| 事件 | 呼叫者 | 被呼叫者與結果 |
|---|---|---|
| 檔案管理畫面點選一列 | `FileManagerState` | `OpenedPaths` 加入該路線為最上層; `ScreenNavigator` 彈出到地圖畫面, `MapScreenState` 收集 `OpenedPaths.shown` 後框住它並顯示路線卡 |
| 檔案管理畫面的 "接續錄製" 已開始 | `RecordingControl` | `ScreenNavigator` 彈出到地圖畫面, `MapScreenState` 把地圖移到現在位置 ([§5.14](#sec-5-14)) |
| 匯入完成 | `ImportCoordinator` | `OpenedPaths` 加入該路線為最上層; `ScreenNavigator` 彈出到地圖畫面; `MapScreenState` 收集 `OpenedPaths.shown` 後框住它並顯示路線卡 |
| 改名成功 | `FileManagerState` | `OpenedPaths` 以新指稱取代舊指稱, 地圖改用新名稱; `StatsScreenState.renamed` 更新尚可復原的地點所屬的指稱 |
| 刪除成功 | `FileManagerState` | `OpenedPaths` 移除該路線 |
| 路線卡的 "關閉", 路線清單的 "全部關閉" | `MapScreenState` | `OpenedPaths` 移除路線 |
| 路線卡的 "切換去回程" | `MapScreenState` | `OpenedPaths` 以 `nextPass` 改變該路線最上層的次數; `PathOverlayLayer` 重繪 |
| 路線卡的 "存成圖片" | `MapScreenState` | `ExportCoordinator.saveImage` 把該路線存成圖片 |
| 路線卡的 "製作影片" | `MapScreenState` | `FileManagerState.askVideo` 顯示 "搜尋照片" 或 "製作影片" 對話框 ([§5.4.6](#sec-5-4-6)), 不開啟檔案管理畫面 |
| 製作影片前搜尋到的照片寫入路線檔案 | `ExportCoordinator` | `OpenedPaths` 重新讀取該路線 (若已開啟). `FileManagerState` 於取得結果後重新掃描 |
| 路線卡的 "編輯" | `MapScreenState` | `PlanEditor` 開始編輯該規劃路線 |
| 規劃路線儲存成功 | `PlanEditor` | `OpenedPaths` 以儲存的檔案取代被編輯的原檔, 或加入新檔, 成為最上層. 另存新檔時, 原檔只從地圖上關閉, 檔案不變 |
| 錄製儲存成功或不儲存 (`RecordingStatus.outcome`) | `RecordingControl` | `OpenedPaths` 加入儲存的錄製軌跡為最上層, 或把接續錄製的原檔放回原位置. 原檔移出之前沒有開啟, 或移出後行程重新執行過者, 放在最上層 |
| 點選照片標記 | `MapScreenState` | `ScreenNavigator` 推入照片檢視畫面, 指定路線 (或本次錄製) 與該標記代表的照片 ([§5.4](#sec-5-4)) |
| 從軌跡移除照片 | `PhotoViewerState` | 已開啟的路線由 `OpenedPaths` 重新讀取; 本次錄製向錄製服務送出 `removePhoto`. `PhotoLookup` 隨之更新 |
| 按 "編輯描述" | `PhotoViewerState`, `FileManagerState` | `PhotoDescriptionEditor` 開啟 "照片描述" 對話框 |
| 描述儲存成功 | `PhotoDescriptionEditor` | 已開啟的路線由 `OpenedPaths` 重新讀取; 本次錄製由 `RecordingStatus.photos` 更新. `saved` 使 "製作影片" 對話框更新描述與影片的全長 |
| 照片的寫入使路線指稱改變 (加入, 描述與移除) | `ExportCoordinator`, `PhotoDescriptionEditor`, `PhotoViewerState`, 經 `MainActivity` 提供的 `onRenamed` | 依序為 `ScreenNavigator.renamed`, `FileManagerState.renamed`, `StatsScreenState.renamed` 與 `OpenedPaths.renamed`, 皆改用新的指稱 ([§4.2.7](#sec-4-2-7)) |
| 編輯中或錄製中按 "統計", 路線卡或檔案管理畫面的 "統計" | `MapScreenState`, `FileManagerState` | `ScreenNavigator` 推入統計畫面並帶有統計的對象, `MainActivity` 隨畫面的堆疊把它交給 `StatsScreenState.show` |
| 統計畫面寫入移除或復原的地點 | `StatsScreenState` | `OpenedPaths` 重新讀取該路線 (若已開啟); 指稱改變時以新指稱取代. 檔案管理畫面在統計畫面之下時, `FileManagerState.filesChanged` 重新掃描 |

## <a id="sec-6-9"></a>6.9 訊息文字與顯示的時間

畫面與通知的逐字文字如[表 6-3](#tab-6-3). 每則訊息須告知的內容由 PES 表 11-8 規定, 載體依 UX §4.7 的規則選擇, 文字可以在不改變該內容的前提下調整. 文字依下列規則:

- 畫面上的引號一律為「」. 表中以「」括住整段文字時, 其中的引號寫為『』, 畫面上仍顯示「」.
- 編號以 M 開頭, 固定不變. 改字時沿用編號, 刪除的編號不再使用, 新增的訊息取下一個未用過的編號. 情形的名稱與 PES 表 11-8 相同者即對應該情形. 匯入的三種時間情形對應 PES 的 "無法匯入為錄製軌跡". 其餘為 PES 規定的對話框, 畫面與項目的文字.
- 以 `{}` 括住的部分代入實際的值. 下載失敗的各項原因代入其他訊息的 {原因}, 因此不帶句號.
- 載體欄的 "限時" 指畫面下方的限時訊息, "banner" 指地圖上方的 banner, "輔助文字" 指對話框名稱欄或單選項下方的說明, "朗讀文字" 指螢幕朗讀程式讀出而畫面上不顯示的文字. 載體為畫面, 卡片或面板的名稱者, 以及載體為對話框而沒有標題與按鍵者, 是顯示於該處之內的文字 (UX §4.7). 顯示於對話框之內的回饋不計時, 隨對話框關閉而消失 (PES §11.2).
- 限時訊息顯示 4 秒, 附有按鍵者顯示 8 秒. 主 Activity 不在螢幕上時不計時, 回到螢幕後重新計滿.
- 數則限時訊息依發出的順序逐一顯示. 沒有按鍵而文字與最後一則待顯示者相同時不再加入, 使連續的相同操作只告知一次. 未採用以新訊息取代目前的訊息, 那會使附 "復原" 的訊息提前消失.

> <a id="tab-6-3"></a><small>表 6-3. 訊息文字</small>

| 編&#8288;號&numsp;&numsp; | 功&#8288;能&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 情形 | 載&#8288;體&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 文字 |
|:---|:---|:---|:---|:---|
| M001 | 權限 | 所有檔案存取權的說明 | 對話框 | 標題「需要『所有檔案存取權』」, 內文「Jiudge 會把規劃路線和錄製軌跡存在『文件／Jiudge』資料夾，這樣即使解除安裝，檔案仍會保留，重新安裝後也能直接讀取。因此需要取得『所有檔案存取權』。Jiudge 只會讀寫這個資料夾，以及讀取相機拍攝的照片。」, 按鍵「前往設定」「以後再說」 |
| M002 | 權限 | 未取得所有檔案存取權 | 限時 | 沒有檔案存取權，無法讀寫規劃路線和錄製軌跡。 |
| M003 | 權限 | 開始或繼續錄製時未取得精確定位 | 限時 | 沒有精確定位的權限，無法錄製。 |
| M004 | 權限 | 背景定位的說明 | 對話框 | 標題「需要在背景使用定位」, 內文「為了在螢幕關閉或切換到其他 App 時繼續錄製，請把 Jiudge 的定位權限設為『一律允許』。按『繼續』會開啟系統設定，設定好後回到 Jiudge 即可錄製。」, 按鍵「繼續」「取消」 |
| M005 | 權限 | 未取得背景定位 | 限時 | 定位權限尚未設為「一律允許」，無法錄製。 |
| M006 | 權限 | 電池用量限制的建議 | 對話框 | 標題「建議解除電池用量限制」, 內文「手機長時間靜止且螢幕關閉時（例如休息時），系統的省電功能可能暫停錄製，導致軌跡出現缺口。按『前往允許』後，請在系統對話框中選擇『允許』。按『略過』仍會開始錄製。」, 按鍵「前往允許」「略過」 |
| M007 | 權限 | 權限被拒且系統不再詢問 | 對話框 | 標題「需要{權限名稱}」, 內文「{權限的用途}。請按『前往設定』，在 Jiudge 的權限設定中開啟。」, 按鍵「前往設定」「取消」 |
| M008 | 權限 | 只允許概略位置 | banner | 目前只允許概略位置，誤差可能達數百公尺。點此改為精確位置。 |
| M009 | 權限 | 未允許定位 | banner | 尚未允許 Jiudge 使用定位，點此允許。 |
| M010 | 下載 | 下載畫面的標題 | 下載畫面 | 下載離線地圖 |
| M011 | 下載 | 下載畫面的說明 | 下載畫面 | 第一次使用前，需要下載台灣地形圖、地形陰影和路線規劃資料，共約 {下載總量}。建議使用 Wi-Fi。下載期間可以關閉螢幕或切換到其他 App。尚未取得下載總量時省略「，共約 {下載總量}」 |
| M012 | 下載 | 開始下載的按鍵 | 下載畫面 | 開始下載（約 {下載總量}） |
| M013 | 下載 | 下載中 | 下載畫面 | 正在下載{項目}　{百分比}（第 {n}／{總數} 項） |
| M014 | 下載 | 安裝中 | 下載畫面 | 正在安裝{項目}　{百分比}（第 {n}／{總數} 項） |
| M015 | 下載 | 空間不足 | 下載畫面 | 儲存空間不足：需要約 {所需空間}，目前只剩 {剩餘空間}。 |
| M016 | 下載 | 失敗 | 下載畫面 | 下載失敗：{原因}。已下載的部分會保留，重試時會接續下載。 |
| M017 | 下載 | 失敗的原因, 無法連線 | 下載畫面, 對話框 | 無法連上地圖網站，請檢查網路連線 |
| M018 | 下載 | 失敗的原因, 網站回應錯誤 | 下載畫面, 對話框 | 地圖網站暫時無法下載（錯誤代碼 {代碼}） |
| M019 | 下載 | 失敗的原因, 下載中斷 | 下載畫面, 對話框 | 下載中斷，請檢查網路連線 |
| M020 | 下載 | 失敗的原因, 檔案損毀 | 下載畫面, 對話框 | {項目}下載不完整，重試時會重新下載 |
| M021 | 下載 | 失敗的原因, 儲存空間不足 | 下載畫面, 對話框 | 儲存空間不足，請清出空間後再試 |
| M022 | 下載 | 下載的通知 | 通知 | 標題「下載地圖資料」, 內容「正在下載{項目}（{百分比}）」, 按鍵「取消」 |
| M023 | 下載 | 地圖就緒前收到 GPX 檔 | 限時 | 地圖下載完成後，會接著匯入這個 GPX 檔。 |
| M024 | 地圖更新 | 對話框的標題與版本 | 對話框 | 標題「地圖更新」, 首行「目前版本：{地圖版本}」. 讀不到版本時為「目前版本：無法讀取」 |
| M025 | 地圖更新 | 檢查中 | 對話框 | 正在檢查是否有新版… |
| M026 | 地圖更新 | 項目的狀態 | 對話框 | {項目}：已是最新版 / {項目}：有新版（{日期}） / {項目}：無法確認版本 / {項目}：檢查失敗 |
| M027 | 地圖更新 | 全部最新 | 對話框 | 所有地圖資料都是最新版。 |
| M028 | 地圖更新 | 檢查失敗 | 對話框 | 無法連上地圖網站，請檢查網路連線。按鍵「重試」 |
| M029 | 地圖更新 | 更新的按鍵 | 對話框 | 更新（約 {下載量}） / 重新下載（約 {下載量}） / 關閉 |
| M030 | 地圖更新 | 空間不足 | 對話框 | 儲存空間不足：更新需要約 {所需空間}，目前只剩 {剩餘空間}。 |
| M031 | 地圖更新 | 更新進行中 | 對話框 | 正在下載{項目}（{百分比}）, 按鍵「取消更新」「關閉」 |
| M032 | 地圖更新 | 下載完成而尚未套用 | 對話框 | 新版地圖已下載完成。按鍵「套用」「關閉」 |
| M033 | 地圖更新 | 進度 | banner | 正在更新地圖：下載{項目}（{百分比}）, 按鍵「取消」 |
| M034 | 地圖更新 | 下載完成 | banner | 新版地圖已下載完成，點此套用。 |
| M035 | 地圖更新 | 已套用 | 限時 | 已改用新版地圖。 |
| M036 | 地圖更新 | 失敗 | 對話框 | 標題「地圖更新失敗」, 內文「{原因}。已下載的部分會保留，重試時會接續下載。目前的地圖不受影響。」, 按鍵「確定」 |
| M037 | 地圖更新 | 套用失敗 | 對話框 | 標題「地圖更新失敗」, 內文「{原因}。新版地圖已下載完成，可以再次套用。目前的地圖不受影響。」, 按鍵「確定」 |
| M038 | 地圖更新 | 更新的通知 | 通知 | 標題「更新地圖資料」, 內容「正在下載{項目}（{百分比}）」, 按鍵「取消」 |
| M039 | 地圖資料 | 底圖或地圖樣式在使用中無法讀取 | 對話框 | 標題「無法讀取地圖」, 內文「請重新開啟 Jiudge，再依畫面指示重新下載地圖資料。」, 按鍵「確定」 |
| M040 | 現在位置 | 按定位鍵時尚未取得定位 | 限時 | 定位中，取得位置後地圖會自動移到現在位置。 |
| M041 | 現在位置 | 定位資訊 | 對話框 | 標題「定位資訊」, 按鍵「關閉」 |
| M042 | 現在位置 | 定位資訊的各列 | 對話框 | 海拔（高程資料） / 海拔（衛星定位） / 定位狀態 / 衛星數（使用中／可見） / 平均訊號強度 / 水平精度 / 垂直精度 / 速度 |
| M043 | 現在位置 | 定位狀態的值 | 對話框 | 衛星定位 / 網路定位 / 位置過舊 / 定位功能已關閉 |
| M044 | 現在位置 | 平均訊號強度的值 | 對話框 | 良好 / 普通 / 微弱 |
| M045 | 現在位置 | 沒有資料的項目, 以及位置過舊時的精度與速度 | 對話框 | -- |
| M046 | 地點搜尋 | 準備地點搜尋 | banner | 正在準備地點搜尋…{百分比} |
| M047 | 地點搜尋 | 準備失敗 | banner | 地點搜尋準備失敗，下次開啟 Jiudge 時會再試一次。 |
| M048 | 地點搜尋 | 準備中而輸入不是座標 | 對話框 | 地點搜尋還在準備中，目前只能輸入座標。 |
| M049 | 地點搜尋 | 準備失敗而輸入不是座標 | 對話框 | 地點搜尋無法使用，目前只能輸入座標。 |
| M050 | 地點搜尋 | 對話框 | 對話框 | 標題「搜尋地點」, 輸入欄提示「地點名稱或座標」, 按鍵「關閉」 |
| M051 | 地點搜尋 | 輸入欄空白 | 對話框 | 輸入地點名稱或座標，例如「玉山」或「23.47, 120.957」 |
| M052 | 地點搜尋 | 沒有結果 | 對話框 | 找不到符合的地點 |
| M053 | 地點搜尋 | 結果過多 | 對話框 | 符合的地點超過 50 個，請輸入更完整的名稱。 |
| M054 | 座標 | 座標已複製 | 限時 | 已複製座標。 |
| M055 | 座標 | 座標格式的名稱 | 座標卡, 對話框 | WGS84 十進位度 / WGS84 度分 / WGS84 度分秒 / TWD97 二度分帶 / TWD67 二度分帶. 二度分帶之後附「東經 {中央經線} 度分帶」, 該格式沒有座標時為「--」 |
| M056 | 座標 | 海拔 | 座標卡, 地點卡 | 海拔. 查不到時, 座標卡的值為「--」 |
| M057 | 符號說明 | 符號說明模式的提示 | banner | 點一下地圖上的符號，或把符號移到中央的準心後按「查詢」。 |
| M058 | 符號說明 | 沒有符號 | 限時 | 這裡沒有可查詢的符號。 |
| M059 | 符號說明 | 候選清單 | 對話框 | 標題「選擇符號（{數量}）」, 按鍵「取消」 |
| M060 | 符號說明 | 沒有中文名稱 | 符號卡 | 未知的符號 |
| M061 | 符號說明 | 路面 | 符號卡 | 路面 |
| M062 | 符號說明 | 符號卡的按鍵 | 符號卡 | 關閉 |
| M063 | 規劃與量測 | 準心附近沒有步道或道路 | 限時 | 準心附近沒有步道或道路。 |
| M064 | 規劃與量測 | 找不到路線 | 限時 | 找不到通往這裡的步道或道路。 |
| M065 | 規劃與量測 | 會經過艱難路線 | 限時 | 前往這裡會經過艱難路線。如果要走，請把點加在艱難路線上。 |
| M066 | 規劃與量測 | 計算時間過長 | 限時 | 路線計算太久，請在近一點的地方加點。 |
| M067 | 規劃與量測 | 在最後一點旁邊加入一點 | 限時 | 這裡和最後一點太近了。 |
| M068 | 規劃與量測 | 路網資料無法讀取 | 對話框 | 標題「無法讀取路網資料」, 內文「請重新開啟 Jiudge，再依畫面指示重新下載路網資料。」, 按鍵「確定」 |
| M069 | 規劃 | 放棄未儲存的變更 | 對話框 | 標題「放棄編輯」, 內文「有變更尚未儲存，確定要放棄嗎？」, 按鍵「放棄」「繼續編輯」 |
| M070 | 規劃 | 儲存新規劃 | 對話框 | 標題「儲存規劃路線」, 欄位「名稱」, 按鍵「儲存」「取消」 |
| M071 | 規劃 | 儲存既有的規劃路線 | 對話框 | 標題「儲存規劃路線」, 選項「存檔」(說明「以修改後的內容更新『{名稱}』。」),「另存新檔」(說明「用另一個名稱儲存，原本的『{名稱}』不變。」), 按鍵「取消」 |
| M072 | 規劃 | 另存新檔 | 對話框 | 標題「另存新檔」, 欄位「名稱」, 按鍵「儲存」「取消」 |
| M073 | 規劃 | 已儲存 | 限時 | 已儲存「{名稱}」。 |
| M074 | 規劃 | 未儲存的規劃 | 對話框 | 標題「未儲存的規劃」, 內文「上次的規劃還沒有儲存，要繼續編輯嗎？」, 按鍵「繼續編輯」「放棄」 |
| M075 | 規劃 | 規劃草稿無法讀取 | 限時 | 上次未儲存的規劃無法讀取，已捨棄。 |
| M076 | 共通 | 名稱重複 | 輔助文字 | 已經有同名的規劃路線或錄製軌跡，請換一個名稱。 |
| M077 | 共通 | 清除輸入欄的按鍵 | 朗讀文字 | 清除文字 |
| M078 | 共通 | 儲存失敗 | 對話框 | 標題「儲存失敗」, 內文「{原因}」, 按鍵「確定」 |
| M079 | 地圖上的路線 | 沒有高程資料而開啟坡度 | 限時 | 沒有高程資料，無法顯示坡度。 |
| M080 | 地圖上的路線 | 點選處有數條路線 | 對話框 | 標題「選擇路線」, 按鍵「取消」 |
| M081 | 地圖上的路線 | 路線清單 | 面板 | 標題「地圖上的路線」, 末列「全部關閉」 |
| M082 | 管理 | 檔案位置 | 檔案管理畫面 | 檔案位置：文件／Jiudge |
| M083 | 管理 | 無法讀取的檔案 | 檔案管理畫面 | 有 {數量} 個檔案無法讀取。 |
| M084 | 管理 | 搜尋欄與排序 | 檔案管理畫面 | 搜尋欄的提示「搜尋名稱」, 排序的選項「依加入時間」「依活動日期」 |
| M085 | 管理 | 清單沒有項目 | 檔案管理畫面 | 還沒有錄製軌跡。 / 還沒有規劃路線。 / 找不到符合的名稱。 |
| M086 | 管理 | 列的註明 | 檔案管理畫面 | 匯入 / 錄製中 |
| M087 | 管理 | 點選接續錄製中的列 | 限時 | 這條軌跡正在接續錄製，已經顯示在地圖上。 |
| M088 | 管理 | 開啟失敗 | 對話框 | 標題「無法開啟」, 內文「{原因}」, 按鍵「確定」 |
| M089 | 管理 | 改名對話框 | 對話框 | 標題「改名」, 欄位「名稱」, 按鍵「確定」「取消」 |
| M090 | 管理 | 已改名 | 限時 | 已改名為「{名稱}」。 |
| M091 | 管理 | 改名失敗 | 對話框 | 標題「改名失敗」, 內文「{原因}」, 按鍵「確定」 |
| M092 | 管理 | 刪除的確認 | 對話框 | 標題「刪除」, 內文「確定要刪除『{名稱}』嗎？刪除後無法復原。」. 已開啟者再加上「它會從地圖上移除。」. 按鍵「刪除」「取消」 |
| M093 | 管理 | 已刪除 | 限時 | 已刪除「{名稱}」。 |
| M094 | 管理 | 刪除失敗 | 對話框 | 標題「刪除失敗」, 內文「{原因}」, 按鍵「確定」 |
| M095 | 匯入 | 名稱對話框 | 對話框 | 標題「匯入 GPX」, 欄位「名稱」, 單選項「錄製軌跡」「規劃路線」, 按鍵「匯入」「取消」 |
| M096 | 匯入 | 檔案完全沒有時間 | 輔助文字 | 檔案沒有時間，只能匯入為規劃路線。 |
| M097 | 匯入 | 檔案有些點沒有時間 | 輔助文字 | 有些點沒有時間，只能匯入為規劃路線。 |
| M098 | 匯入 | 時間順序顛倒 | 輔助文字 | 時間的先後順序不正確，只能匯入為規劃路線。 |
| M099 | 匯入 | 已匯入 | 限時 | 已匯入「{名稱}」。 |
| M100 | 匯入 | 匯入失敗 | 對話框 | 標題「無法匯入」, 內文依原因為「檔案超過 50 MB。」「這不是有效的 GPX 檔。」「檔案裡的點少於 2 個。」「無法讀取這個檔案。」或「{寫入失敗的原因}」, 按鍵「確定」 |
| M101 | 匯入 | 編輯中收到 GPX 檔 | 限時 | 正在編輯規劃路線，無法匯入 GPX。請先儲存或放棄編輯。 |
| M102 | 統計 | 本次錄製與新規劃的標題 | 統計畫面 | 本次錄製 / 新規劃 |
| M103 | 統計 | 只有部分的點有時間 | 統計畫面 | 時間與速度只包含有記錄時間的部分。 |
| M104 | 統計 | 時間的先後順序不正確 | 統計畫面 | 時間的先後順序不正確，因此不顯示時間與速度。 |
| M105 | 統計 | 沒有高程資料 | 統計畫面 | 沒有高程資料，無法顯示高程剖面圖。 |
| M106 | 統計 | 計算失敗 | 對話框 | 標題「無法計算統計資料」, 內文「{原因}」, 按鍵「確定」 |
| M107 | 統計 | 橫軸的切換鍵 | 統計畫面 | 距離 / 時間 |
| M108 | 統計 | 游標資訊的項目 | 統計畫面 | 距離 / 海拔 / 坡度 / 時刻 / 經過時間. 游標在地點上時另有地點的名稱與類別 |
| M109 | 統計 | 游標在地點上時的按鍵 | 統計畫面 | 移除 |
| M110 | 統計 | 已移除地點 | 限時 | 已移除「{名稱}」。 按鍵「復原」 |
| M111 | 統計 | 地點寫入失敗 | 對話框 | 標題「無法儲存地點」, 內文「{原因}」, 按鍵「確定」 |
| M112 | 錄製 | 錄製的狀態 | 錄製狀態列 | 錄製中 / 已暫停 / 定位中（精度 {精度} 公尺） / 定位中 |
| M113 | 錄製 | 錄製的資訊 | 錄製狀態列 | {距離}　{經過時間}　爬升 {累計爬升} |
| M114 | 錄製 | 開始或接續錄製失敗 | 對話框 | 標題「無法開始錄製」, 內文「{原因}」, 按鍵「確定」 |
| M115 | 錄製 | 接續錄製的確認 | 對話框 | 標題「接續錄製」, 內文「新的軌跡會接在『{名稱}』的最後面，儲存後會取代原本的檔案。」, 按鍵「開始接續」「取消」 |
| M116 | 錄製 | 結束錄製 | 對話框 | 標題「結束錄製」, 欄位「名稱」, 按鍵「儲存」「不儲存」「取消」 |
| M117 | 錄製 | 點不足而不能儲存 | 輔助文字 | 還沒有錄到軌跡，無法儲存。 |
| M118 | 錄製 | 已儲存 | 限時 | 已儲存「{名稱}」。 |
| M119 | 錄製 | 不儲存的確認, 新錄製 | 對話框 | 標題「不儲存這次錄製」, 內文「這次錄製的軌跡會刪除，而且無法復原。」, 按鍵「不儲存」「取消」 |
| M120 | 錄製 | 不儲存的確認, 接續錄製 | 對話框 | 標題「不儲存這次錄製」, 內文「這次新增的內容會刪除，『{名稱}』原本的內容不受影響。」, 按鍵「不儲存」「取消」 |
| M121 | 錄製 | 未儲存的錄製 | 對話框 | 標題「未儲存的錄製」, 內文「上次的錄製（{時刻} 開始，已走 {距離}）還沒有儲存。」, 按鍵「繼續錄製」「結束錄製」 |
| M122 | 錄製 | 未儲存的錄製無法讀取 | 限時 | 上次未儲存的錄製無法讀取。 |
| M123 | 錄製 | 錄製的通知 | 通知 | 標題「錄製中」或「已暫停」, 內容「{經過時間}・{距離}」. 已暫停時有按鍵「繼續錄製」 |
| M124 | 錄製 | 定位功能關閉 | banner, 通知 | banner「手機的定位功能已關閉，目前無法記錄位置。點此開啟。」, 錄製通知的內容「定位功能已關閉」 |
| M125 | 錄製 | 定位訊號中斷 | banner, 通知 | banner「已經 {分鐘} 分鐘收不到定位訊號。」, 錄製通知的內容「{分鐘} 分鐘收不到定位訊號」 |
| M126 | 錄製 | 異常通知 | 通知 | 標題「錄製異常」, 內容依異常為「手機的定位功能已關閉」「已經 5 分鐘收不到定位訊號」或「無法寫入軌跡，錄製已暫停」 |
| M127 | 錄製 | 通知未授予 | banner | 通知已關閉，螢幕關閉時無法得知錄製狀態。點此開啟通知。 |
| M128 | 錄製 | 寫入失敗 | 對話框 | 標題「錄製已暫停」, 內文「無法寫入軌跡（{原因}），錄製已暫停。已記錄的位置都已保存。」, 按鍵「確定」 |
| M129 | 照片 | 照片無法讀取 | 照片檢視畫面 | {原因}。 |
| M130 | 照片 | 目前的張數 | 照片檢視畫面 | {第幾張}／{總張數} |
| M131 | 照片 | 照片檢視畫面的按鍵 | 照片檢視畫面 | 編輯描述 / 從軌跡移除 |
| M132 | 照片 | 照片描述 | 對話框 | 標題「照片描述」, 欄位「描述」, 按鍵「儲存」「取消」 |
| M133 | 照片 | 移除失敗 | 對話框 | 標題「移除失敗」, 內文「{原因}」, 按鍵「確定」 |
| M134 | 照片 | 移除的確認 | 對話框 | 標題「移除照片」, 內文「要把這張照片從這條路線中移除嗎？相簿裡的照片不受影響。」. 有描述時再加上「照片的描述會一併刪除，而且無法復原。」, 按鍵「移除」「取消」 |
| M135 | 匯出, 影片 | 已有同名的檔案 | 對話框 | 標題「檔案已經存在」, 內文「已經有『{檔名}』，要怎麼處理？」, 選項「取代」(說明「原本的檔案會被刪除，無法復原。」),「自動編號」(說明「存成『{編號後的檔名}』。」),「重新命名」(說明「自己輸入檔案的名稱。」), 按鍵「取消」 |
| M136 | 匯出, 影片 | 重新命名 | 對話框 | 標題「重新命名」, 欄位「檔案的名稱」, 按鍵「匯出」「取消」 |
| M137 | 匯出, 影片 | 重新命名的名稱也已有同名的檔案 | 輔助文字 | 已經有同名的檔案，請換一個名稱。 |
| M138 | 匯出 | 已匯出 | 限時 | 已存到 {檔案位置}。 按鍵「開啟位置」 |
| M139 | 匯出 | 無法開啟檔案所在的資料夾 | 限時 | 這支手機無法直接開啟資料夾，檔案位於 {檔案位置}。 |
| M140 | 匯出 | 匯出或分享失敗 | 對話框 | 標題「匯出失敗」, 分享時為「分享失敗」, 內文「{原因}」, 按鍵「確定」 |
| M141 | 影片 | 錄製軌跡沒有照片 | 對話框 | 標題「搜尋照片」, 內文「這條錄製軌跡沒有照片。要搜尋手機裡錄製這條軌跡時拍攝的照片嗎？找到的照片會加入這條錄製軌跡。」, 按鍵「搜尋」「不搜尋」 |
| M142 | 影片 | 正在搜尋照片 | 對話框 | 正在搜尋錄製這條軌跡時拍攝的照片… |
| M143 | 影片 | 搜尋後加入照片 | 對話框 | 已找到 {張數} 張照片，並加入這條錄製軌跡。 |
| M144 | 影片 | 搜尋後沒有找到照片 | 對話框 | 找不到錄製這條軌跡時拍攝的照片。 |
| M145 | 影片 | 搜尋失敗 | 對話框 | 標題「搜尋失敗」, 內文「{原因}」, 按鍵「確定」 |
| M146 | 影片 | 設定長度與選擇照片 | 對話框 | 標題「製作影片」, 滑桿「影片長度」與「{秒數} 秒」, 按鍵「開始製作」「取消」. 有照片時另有說明「選擇要放進影片的照片。」, 「已選 {張數}／{總張數} 張，加上照片後全長 {分}:{秒}」, 按鍵「全選」「全部不選」, 以及每張照片的按鍵「編輯描述」 |
| M147 | 影片 | 開始製作 | 限時 | 已開始製作影片，進度顯示在地圖上方。 |
| M148 | 影片 | 製作中 | banner, 通知 | banner「正在製作影片…{百分比}」, 按鍵「取消」. 通知的標題「製作影片」, 內容「{百分比}」 |
| M149 | 影片 | 製作完成 | 通知, 限時 | 通知的標題「影片已完成」, 內容「{檔案位置}」. 限時訊息「影片已存到 {檔案位置}。」, 按鍵「開啟位置」 |
| M150 | 影片 | 製作失敗 | 通知, 對話框 | 通知的標題「影片製作失敗」. 對話框的標題「影片製作失敗」, 內文「{原因}」, 按鍵「確定」 |
| M151 | 主選單 | 主選單的項目 | 主選單 | 狀態檢查 / 設定 / 地圖更新 / 關於 |
| M152 | 主選單 | 設定 | 對話框 | 標題「設定」, 項目「畫面方向」(選項「自動旋轉」「直式」「橫式」) 與開關「錄製時螢幕保持開啟」 |
| M153 | 主選單 | 關於的對話框 | 對話框 | 標題「關於」, 各列「版本」「地圖版本」「資料來源」, 按鍵「關閉」 |
| M154 | 主選單 | 資料來源的內容 | 對話框 | 「地圖：魯地圖 rudymap.tw」「地圖資料：© OpenStreetMap contributors（ODbL）openstreetmap.org/copyright」「路網資料：BRouter brouter.de」「高程：內政部20公尺網格數值地形模型資料，由魯地圖轉換（政府資料開放授權條款-第1版）」「馬祖、烏坵與北方三島的高程：ALOS World 3D - 30m（JAXA），由魯地圖轉換」「樣式：Elevate by Tobias Kühn（CC BY-NC-SA 3.0）」 |
| M155 | 狀態檢查 | 畫面的標題與項目 | 狀態檢查畫面 | 標題「狀態檢查」, 項目「檔案存取」「精確定位」「背景定位」「通知」「電池用量限制」「手機的定位功能」「地圖版本」 |
| M156 | 狀態檢查 | 項目的狀態 | 狀態檢查畫面 | 已允許 / 未允許 / 只允許概略位置 / 已解除 / 未解除（建議解除） / 已開啟 / 已關閉 |
| M157 | 狀態檢查 | 地圖版本的狀態 | 狀態檢查畫面 | 目前版本：{地圖版本} / 目前版本：無法讀取 / 正在下載{項目}（{百分比}） / 新版地圖已下載完成。 |
| M158 | 狀態檢查 | 項目的按鍵 | 狀態檢查畫面 | 允許 / 解除 / 開啟 / 檢查更新 / 取消 / 套用 |
| M159 | 狀態檢查 | 必要項目已完成 | 狀態檢查畫面 | 錄製必要的項目都已完成。 |
| M160 | 卡片與面板 | 路線卡 | 卡片 | 項目「照片」, 其值「{張數} 張」; 按鍵「統計」「編輯」「接續錄製」「關閉」, 「更多」的選單「切換去回程」「存成圖片」「製作影片」 |
| M161 | 卡片與面板 | 錄製面板 | 面板 | 項目「照片」, 其值「{張數} 張」; 按鍵「暫停」「繼續錄製」「結束」「本次統計」 |
| M162 | 卡片與面板 | 地點卡 | 卡片 | 按鍵「回到搜尋結果」「關閉」 |
| M163 | 卡片與面板 | 座標卡 | 卡片 | 按鍵「關閉」 |

## <a id="sec-6-10"></a>6.10 地圖畫面的狀態與事件

地圖畫面的四種狀態 (`MapMode`) 之間的轉換如[圖 6-2](#fig-6-2), 各狀態遇到各事件的結果如[表 6-5](#tab-6-5). 錄製的狀態 ([§7.5](#sec-7-5)) 與地圖畫面的狀態互相獨立, 錄製在任何狀態中皆照常進行.

> <a id="fig-6-2"></a><small>圖 6-2. 地圖畫面的狀態轉換</small>

```mermaid
stateDiagram-v2
    state "地圖狀態" as map
    state "規劃路線的編輯" as edit
    state "量測" as measure
    state "符號說明模式" as identify
    [*] --> map
    map --> edit : 規劃, 路線卡的編輯
    edit --> map : 儲存, 放棄編輯
    map --> measure : 量測
    measure --> map : 結束
    map --> identify : 符號說明鍵
    identify --> map : 符號說明鍵, 取消
```

> <a id="tab-6-5"></a><small>表 6-5. 地圖畫面的狀態與事件</small>

| 事件 | 地圖狀態 | 規劃路線的編輯 | 量測 | 符號說明模式 |
|:---|:---|:---|:---|:---|
| 按 "規劃" 或路線卡的 "編輯" | 進入規劃路線的編輯 | 不適用 | 不適用 | 不適用 |
| 按 "量測" | 進入量測 | 不適用 | 不適用 | 不適用 |
| 按符號說明鍵 | 進入符號說明模式 | 不適用 | 不適用 | 回到地圖狀態 |
| 選擇搜尋或座標的結果 | 顯示地點卡 | 地圖置中於該點, 準心對準該點 | 地圖置中於該點, 準心對準該點 | 不適用 |
| 按 "統計" 或 "本次統計" | 開啟統計畫面, 關閉後回到地圖狀態 | 開啟統計畫面, 關閉後回到編輯 | 不適用 | 不適用 |
| 按 "儲存" 並完成 | 不適用 | 回到地圖狀態 | 不適用 | 不適用 |
| 按 "放棄編輯", "結束" 或 "取消" | 不適用 | 回到地圖狀態, 有變更時先確認 | 回到地圖狀態 | 回到地圖狀態 |
| 按返回鍵 | 依序為收起卡片或面板 (由路線清單開啟的路線卡則回到路線清單), 恢復隱藏的按鍵, 離開 Jiudge | 路線計算中時取消計算, 否則同按 "放棄編輯" | 路線計算中時取消計算, 否則同按 "結束" | 有符號卡或候選清單時將其關閉, 否則同按 "取消" |
| 單擊已開啟的路線 | 選擇該路線, 顯示其路線卡 | 無作用 | 無作用 | 查詢點選處的符號 |
| 單擊現在位置標記 | 顯示 "定位資訊" 對話框 | 無作用 | 無作用 | 查詢點選處的符號 |
| 單擊照片標記 (照片開關為開啟時) | 開啟照片檢視畫面, 關閉後回到地圖狀態. 按鍵隱藏時亦同, 按鍵維持隱藏 | 不適用 | 不適用 | 不適用 |
| 單擊地圖的空白處 | 有卡片或面板時將其收起, 否則切換按鍵的隱藏 | 無作用 | 無作用 | 查詢點選處的符號 |
| 長按地圖 | 長按現在位置標記以外之處時顯示座標卡, 長按現在位置標記時無作用 | 無作用 | 無作用 | 無作用 |
| 按 "檔案", "路線" 或錄製狀態列 | 開啟檔案管理畫面, 路線清單或錄製面板 | 不適用 | 不適用 | 不適用 |
| 收到 GPX 檔 | 匯入 ([§6.4](#sec-6-4)) | 不匯入, 顯示訊息 | 結束量測後匯入 | 回到地圖狀態後匯入 |
| 套用新的地圖資料 | 維持 | 維持 | 維持 | 維持 |

表中的 "不適用" 表示該狀態下沒有引發該事件的按鍵或標記. 按鍵隱藏時的單擊依 [§5.8](#sec-5-8). 符號說明模式中, 符號卡或候選清單顯示時, 單擊地圖不查詢符號. 編輯中的點少於 2 點時, "統計" 與 "儲存" 停用; 本次錄製的點合計少於 2 點時, "本次統計" 停用.

## <a id="sec-6-11"></a>6.11 操作的流程

首次下載, 地圖更新, 地點搜尋與匯入 GPX 檔的步驟依序如[表 6-6](#tab-6-6) 至[表 6-9](#tab-6-9). 製作影片前搜尋照片的步驟見 [§5.4.6](#sec-5-4-6).

> <a id="tab-6-6"></a><small>表 6-6. 首次下載的流程</small>

| 步&#8288;驟 | 使用者操作 | 畫面與處理 |
|:---|:---|:---|
| 1 | 開啟 Jiudge | 下載畫面顯示須下載的內容, 以 `measure` 取得的下載總量, 建議使用 Wi-Fi 的說明, 以及 "開始下載" 鍵 |
| 2 | 按 "開始下載" | 尚未授予通知權限時先要求該權限, 不論是否授予皆開始下載. 之後顯示下載進度 |
| 3 | 等待, 或切換到其他 App, 或關閉螢幕 | 顯示目前的項目, 百分比與第幾項. 不在 Jiudge 畫面時由通知顯示 |
| 4 | 無 | 全部項目安裝完成後, 首次下載時開啟狀態檢查畫面, 其餘情形進入地圖畫面 ([§6.3](#sec-6-3)) |

> <a id="tab-6-7"></a><small>表 6-7. 地圖更新的流程</small>

| 步&#8288;驟 | 使用者操作 | 畫面與處理 |
|:---|:---|:---|
| 1 | 在主選單選擇 "地圖更新", 或在狀態檢查畫面按 "檢查更新" | "地圖更新" 對話框顯示目前的地圖版本, 並開始檢查 |
| 2 | 等待 | 逐項顯示四項地圖資料的狀態. 有項目可更新時顯示 "更新" 鍵與下載量 |
| 3 | 按 "更新" | 對話框關閉並開始更新. 地圖上方的 banner, 狀態檢查畫面與通知顯示進度 |
| 4 | 無 | 下載完成後, 地圖上方的 banner 與狀態檢查畫面告知可以套用 |
| 5 | 在兩處之一套用 | 以 `applyPending` 改用新版, 並以限時訊息告知 ([§4.2.1](#sec-4-2-1)) |

> <a id="tab-6-8"></a><small>表 6-8. 地點搜尋的流程</small>

| 步&#8288;驟 | 使用者操作 | 畫面與處理 |
|:---|:---|:---|
| 1 | 按搜尋鍵 | "搜尋地點" 對話框, 輸入欄取得焦點並顯示鍵盤. 輸入欄預填本次執行期間上一次的關鍵字 |
| 2 | 輸入地點名稱的一部分, 或座標 | 每次輸入改變時重新搜尋並更新結果清單 ([§5.5](#sec-5-5)) |
| 3 | 點選一個結果 | 對話框關閉. 地圖置中於該點, 以圖釘標示, 顯示地點卡. 編輯與量測中不顯示地點卡 ([表 6-5](#tab-6-5)) |
| 4a | 按 "回到搜尋結果" | 圖釘與地點卡消失, 回到步驟 2, 保留原關鍵字 |
| 4b | 按 "關閉", 按返回鍵, 或單擊地圖的空白處 | 圖釘與地點卡消失 |

> <a id="tab-6-9"></a><small>表 6-9. 匯入 GPX 檔的流程</small>

| 步&#8288;驟 | 使用者操作 | 畫面與處理 |
|:---|:---|:---|
| 1 | 以檔案挑選器, 開啟或分享選擇 GPX 檔 | 讀取檔案 ([§6.4](#sec-6-4)). 讀取期間顯示處理中的標示 |
| 2 | 無 | "匯入 GPX" 對話框, 名稱欄依 [§5.13](#sec-5-13) 預填, 其下為 "錄製軌跡" 與 "規劃路線" 兩個單選項, 可選的種類依 [§4.4](#sec-4-4) |
| 3 | 確認或修改名稱與種類, 按 "匯入" | 寫入路線檔案. 自檔案管理畫面匯入時, 該畫面關閉. 路線成為已開啟, 地圖框住它並顯示路線卡, 以限時訊息告知已匯入 |

步驟 2 按 "取消" 時不匯入. 名稱重複時停留在步驟 2, 保留輸入的名稱與選擇的種類.

## <a id="sec-6-12"></a>6.12 各畫面的排列

本節規定各畫面的項目在畫面上的位置. 尺寸與元件的設定見 [§6.7](#sec-6-7). 每個可捲動的區域皆可捲動到最後一項, 固定於畫面底部的按鍵不蓋住它; 在最小的支援寬度與最大的字級下, 直式與橫式皆然.

地圖畫面的排列如下, 地圖佔滿整個畫面, 其餘項目疊在其上:

- **左上**, 由上而下為主選單鍵, 符號說明鍵與搜尋鍵.
- **上方**, 左上按鍵的右側為 banner, 其下為編輯與量測中的資訊列.
- **右下**, 由上而下為照片開關, 里程開關, 坡度開關, 步道在上開關, 方向鍵與定位鍵.
- **中央**, 編輯, 量測與符號說明模式中的準心.
- **下方**, 按鍵列. 錄製期間, 錄製狀態列位於按鍵列的左端, 取代 "錄製" 鍵. 按鍵列之上為限時訊息, 以及卡片與面板, 橫式時卡片與面板位於左側. 卡片與面板的按鍵在其內容之下.
- **左下**, 錄製狀態的小型標示, 位於按鍵列之上. 它在錄製期間按鍵隱藏時, 以及地圖狀態以外的狀態中顯示.

其他畫面與對話框的排列如下:

- **下載畫面**, 由上而下為標題, 說明, 各項目, 進度與按鍵.
- **檔案管理畫面**, 由上而下為標題列, Jiudge 資料夾的位置, 無法讀取的檔案數, 搜尋欄與排序, 分頁, 以及清單. 標題列由左而右為關閉鍵, 標題與 "匯入 GPX" 鍵. 清單每列的左側為名稱, 其下為日期與距離, 右端為 "更多" 鍵.
- **統計畫面**, 標題列的左端為關閉鍵, 右端為 "存成圖片" 鍵, 其下為名稱與摘要. 直式時剖面圖在上, 統計數據在下; 橫式時剖面圖在左, 統計數據在右. 橫軸的切換鍵與剖面圖位於同一區. 圖面在直式時左右貼齊畫面的邊緣, 橫式時左緣貼齊, 不與資訊方塊或卡片對齊而內縮, 因為內縮會縮小圖面.
- **游標的資訊方塊**, 位於圖面內 ([§5.10](#sec-5-10)), 圖面內放不下時疊在統計數據之上, 上緣對齊統計數據區, 剖面圖的大小不變. 兩種位置皆依下列規則:
  - 關閉游標鍵固定在方塊的右上角, 不隨內容捲動, 使它在任何字級下皆看得到, 位置也不因游標是否在地點上而改變. 位於它的點選範圍旁的內容, 右側讓出 48 dp, 各列不因它而加高.
  - 數值之下為地點的名稱與類別, "移除" 鍵在同一列的右側. 游標不在地點上時, 沒有這一列.
  - 圖面內的方塊, 數值每列兩項, 分為兩欄. 關閉游標鍵的圖示與第一列的文字垂直置中對齊, 點選範圍向下延伸到第二列, 因此各列數值皆讓出 48 dp, 使兩欄在各列對齊. 上方的間距依字級使點選範圍不超出方塊, 字級 1 倍時為 14 dp, 最小為 8 dp. 游標不在地點上時, 下方的間距為 8 dp. 方塊不捲動, 也沒有分隔線.
  - 圖面外的方塊, 上方的間距為 8 dp, 關閉游標鍵的點選範圍由此開始. 數值依寬度換列, 皆讓出 48 dp. 數值的高度合計不足 48 dp, 即只有一列時, 地點名稱的一列同樣讓出 48 dp. 放不下地點的名稱與 "移除" 鍵時, 該鍵換到下一列靠右. 游標不在地點上時, 數值區的高度至少 48 dp.
  - 圖面外的方塊不超出畫面的下緣. 高度的上限為方塊的位置至畫面下緣的可見範圍, 包含方塊上下的間隔, 隨整頁的捲動更新. 統計數據區自行捲動或位於橫式的右側時, 另不超過該區的高度.
  - 圖面外的方塊內容超過上限時, 在方塊內捲動. 上方的間距不隨內容捲動, 使捲動中的文字不貼齊方塊的上緣. 下方還有內容時, 距下緣 8 dp 處顯示分隔線, 顏色為外框變體色的淺色值, 捲動到底時消失. 內容捲動後, 關閉游標鍵以方塊的底色為底, 使移到其下的文字不與圖示重疊.
- **狀態檢查畫面**, 由上而下為標題列, 必要項目已完成的說明, 必要項目, 建議項目與地圖版本. 每列的左側為項目與狀態, 右端為按鍵.
- **"匯入 GPX" 對話框**, 由上而下為名稱欄, "錄製軌跡" 與 "規劃路線" 兩個單選項, 以及不能選擇某一種類的原因. 兩個單選項上下排列, "錄製軌跡" 在前.

照片檢視畫面依下列規則排列. 描述位於照片之外的區域, 不疊在照片上:

- 直式時, 頂端列依序為關閉鍵, 拍攝時刻與張數, 高度至少 64 dp. 照片在中間, 其下為描述, 最下方為按鍵區, 高度至少 72 dp, 由左而右為 "編輯描述" 與 "從軌跡移除". 一列放不下時, 按鍵換列, 按鍵區隨之加高.
- 描述的區域依文字的高度而定, 最高為畫面高度的四分之一, 超過時在該區域內捲動, 其下緣顯示分隔線. 文字置中. 沒有描述時不佔空間. 照片使用其餘的空間.
- 橫式時, 照片在左, 右側的側欄寬至少 184 dp, 由上而下為關閉鍵, 拍攝時刻, 張數, 描述與兩個上下排列的按鍵. 側欄的寬度依日期與按鍵的文字增加, 描述在其中換行. 描述的文字靠左, 與拍攝時刻的左緣對齊, 使用按鍵以上的其餘高度, 超過時在該區域內捲動, 其下緣顯示分隔線. 這個高度不足 72 dp 時, 整個側欄一起捲動, 使按鍵可以捲動到, 還能向下捲動時側欄的下緣顯示分隔線.
- 滑動到另一張照片時, 描述隨照片更換. 在描述的區域內捲動時不切換照片.

"製作影片" 對話框有照片時依下列規則排列:

- 標題之下為**設定區**, 由上而下為影片長度的滑桿, 選擇照片的說明, 已選取的張數與全長, 以及 "全選" 與 "全部不選". 搜尋後加入照片的說明位於設定區的最上方.
- 設定區之下為照片的方格. 每格由上而下為縮圖, 描述與 "編輯描述" 鍵. 縮圖為正方形, 右上角為核取方塊. 描述至多兩行, 與縮圖相隔 4 dp. "編輯描述" 鍵與縮圖不重疊, 高度至少 48 dp.
- 格寬至少 140 dp, 每列的張數依寬度而定, 間隔 8 dp. 同一列各格的高度相同, 取其中最高的一格. 縮圖對齊該列的上緣, "編輯描述" 鍵貼齊該列的底部, 使同一列的按鍵排在同一條水平線上. 整列皆沒有描述時, 該列不因此增高. 一格的寬度放不下 "編輯描述" 鍵的圖示與文字時省略圖示, 仍放不下時文字分為兩行.
- 高度達 640 dp 且字級未達 1.5 倍時, 設定區固定在方格之上, 只有方格捲動. 其餘情形, 設定區與方格在同一個捲動區域內一起捲動.
- 高度不足 520 dp 且寬度達 600 dp 時左右並列, 左側為寬 320 dp 的設定區, 右側為方格, 兩者各自捲動. 設定區可以捲動時, 其底部顯示分隔線. "取消" 與 "開始製作" 位於標題列的右端, 因此一直可見; 其餘情形位於畫面底部, 靠右排列, 放不下時換列.

不列出照片時, "製作影片" 對話框由上而下為搜尋結果的說明 (搜尋之後, 沒有找到照片或已加入的張數), 影片長度的滑桿與按鍵.

# <a id="sec-7"></a>7. 背景執行

本章規定行程啟動的順序 ([§7.1](#sec-7-1)), 三個前景服務的類型, 鎖與生命週期 ([§7.2](#sec-7-2)), 錄製服務的生命週期 ([§7.3](#sec-7-3)), 數項工作同時進行時的執行緒與資源 ([§7.4](#sec-7-4)), 以及錄製的狀態與事件 ([§7.5](#sec-7-5)).

## <a id="sec-7-1"></a>7.1 行程啟動的順序

行程啟動時依下列順序進行 (AD-8, AD-11, AD-17):

1. `JiudgeApp.onCreate`: 初始化 mapsforge 的圖形工廠, 建立通知頻道 ([§4.3.5](#sec-4-3-5)), 在背景執行緒執行 `ProcessStartup.run`. `ProcessStartup` 依序轉換先前版本的資料 ([§3.4](#sec-3-4)), 清除殘留的暫存 ([§3.3](#sec-3-3)), 刪除不再使用的版本資料夾 ([§3.4](#sec-3-4)), 再把隨 App 安裝的兩個路線計算設定檔複製到 `{app}/routing-profiles/` 取代舊檔 ([§3.4](#sec-3-4)), 再把上一個行程中斷的影片製作記為失敗 ([§2.11](#sec-2-11)). 以上完成之前, 任何模組不讀寫 Jiudge 資料夾與專屬空間; 各模組在第一次讀寫前等待 `ProcessStartup` 完成. 放行之後, `ProcessStartup` 在同一個執行緒刪除先前版本的照片複本 ([§3.1](#sec-3-1)), 不使任何模組等待.
2. 主 Activity 建立時, `LaunchCoordinator` 要求錄製服務進行恢復的檢查 ([§4.1.2](#sec-4-1-2)).
3. `LaunchCoordinator` 經 `MapDataManifest.applyPending` 套用待套用的清單.
4. `LaunchCoordinator` 依地圖資料清單與無法讀取的紀錄檢查四項地圖資料 ([§2.4](#sec-2-4), [§2.5](#sec-2-5)). 有不齊全的項目時顯示下載畫面, 否則進入地圖畫面.
5. 進入地圖畫面時, 依 [§6.5](#sec-6-5) 顯示對話框與訊息, `OpenedPaths` 恢復已開啟的路線.
6. 畫面內的地圖第一次全部繪出後, `PlaceIndex.ensureUpToDate` 檢查地點索引. 建立地點索引佔用處理器, 與地圖同時進行會使地圖較晚出現. 地圖被其他畫面蓋住, 或 10 秒內沒有全部繪出時, 不繼續等待.

套用在檢查之前進行, 因為待套用的清單即為下次啟動要使用的完整清單 (PES §3.3). 未採用先檢查再套用, 那會依即將被取代的舊清單判定是否顯示下載畫面. 行程因下載或影片的通知而啟動時, 同樣先執行第 1 步.

## <a id="sec-7-2"></a>7.2 前景服務

三個服務的類型, 鎖與結束的條件如[表 7-1](#tab-7-1). 前景服務的類型在 `AndroidManifest.xml` 的 `android:foregroundServiceType` 宣告, Android 10 以上並於 `startForeground` 傳入. Android 14 以上須另宣告對應的 `FOREGROUND_SERVICE_*` 權限.

> <a id="tab-7-1"></a><small>表 7-1. 前景服務</small>

| 服&#8288;務&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 前景服務類型 | 持有的鎖 | 結&#8288;束&#8288;的&#8288;條&#8288;件&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; |
|:---|:---|:---|:---|
| 下載服務 | `dataSync` | 喚醒鎖 (`PARTIAL_WAKE_LOCK`) 與 Wi-Fi 鎖 (`WIFI_MODE_FULL_HIGH_PERF`), 自工作開始至結束 | 工作完成, 失敗或取消 |
| 錄製服務 | `location` | 喚醒鎖, 只在錄製中持有; 已暫停時釋放 | 儲存成功或確認不儲存 |
| 影片製作服務 | Android 15 以上為 `mediaProcessing`, Android 14 為 `dataSync`, 兩者皆宣告 | 喚醒鎖, 自製作開始至結束 | 製作完成, 失敗或取消 |

各服務依下列規則處理鎖與系統的限制:

- 鎖在 `try` 的 `finally` 與 `onDestroy` 中釋放, 重複釋放不出錯. 喚醒鎖不設逾時, 由上述的結束條件釋放.
- `onStartCommand` 回傳 `START_NOT_STICKY`, 行程被系統結束後, 服務不由系統自動重新啟動, 因為 PES §9.4 規定錄製在下次啟動時轉為已暫停, PES §3.2 與 §10.4 規定下載與影片由使用者重新開始. 未採用 `START_STICKY`, 它會在使用者不知情時重新開始錄製或下載.
- Android 15 以上 `dataSync` 與 `mediaProcessing` 的服務有累計執行時間的上限, 系統以 `onTimeout` 通知. 下載服務收到時停止並以 `NET_INTERRUPTED` 失敗, 已下載的部分保留供續傳, 查詢下載量與檢查新版時亦同; 影片製作服務收到時以 `ENCODER_FAILED` 失敗.
- 下載的通知至多每 500 ms 更新一次, 因為更新過於頻繁時系統捨棄通知. 安裝階段維持下載的文字與 100%, 進度條改為不定. 查詢下載量與檢查新版的通知由系統延後顯示, 避免一閃即逝, 且沒有 "取消", 因為查詢在數秒內結束.
- 通知權限未授予時, 服務照常以前景服務執行, 只是通知不顯示 (PES 表 2-2).

## <a id="sec-7-3"></a>7.3 錄製服務的生命週期

- 錄製服務只在主 Activity 位於前景時以 `startForegroundService` 啟動 (開始錄製與接續錄製), 恢復錄製同樣只在此時進行, 因為 Android 12 以上不允許自背景啟動前景服務. 未採用在行程啟動時 (`JiudgeApp.onCreate`) 即恢復錄製, 行程可能因通知而在背景啟動, 這時無法啟動前景服務.
- 恢復錄製的命令以 `startService` 送出, 服務檢查後才呼叫 `startForeground`. 未採用 `startForegroundService`, 它要求服務在時限內成為前景服務, 沒有位置權限時無法做到, 系統會使 Jiudge 異常終止.
- 恢復錄製時, 精確與概略位置至少一項已授予, 錄製服務才呼叫 `startForeground`. Android 14 以上, 兩者皆未授予而呼叫定位類型的 `startForeground` 時, 系統擲出 `SecurityException`. 未授予, 或呼叫時仍擲出 `SecurityException` 者, 服務不成為前景服務, 也不發出錄製通知, 其餘的行為與已暫停相同, 使用者仍可以結束錄製而儲存.
- 恢復後的服務不是前景服務期間, `LaunchCoordinator` 以 `Application` 的 context 呼叫 `bindService` 維持它, 因為 Android 8 以上會在 Jiudge 進入背景後停止未綁定的一般服務. 主 Activity 每次進入 `onResume` 而位置權限已授予時, `LaunchCoordinator` 再次送出 `recover()`, 錄製服務成為前景服務並發出已暫停的通知. 服務成為前景服務, 或錄製轉為未錄製時, 解除綁定. 行程在此期間被結束時, 錄製暫存檔不變, 下次啟動時重新恢復.
- 使用者從最近使用的 App 清單移除 Jiudge 時 (`onTaskRemoved`), 錄製服務不做任何事, 錄製與定位繼續 (AD-7). 錄製的通知保留, 點選即回到 Jiudge.
- 錄製中, 錄製服務向 `GpsSource` 提出 `RECORDING` 的要求; 轉為已暫停或未錄製時釋放.
- 寫入失敗時, 錄製服務依 [§2.2](#sec-2-2) 轉為已暫停, 未寫入的內容保留在記憶體中, 發出異常通知. 之後的附加先寫入這些內容 ([§2.2](#sec-2-2)). 使用者按 "繼續錄製" 而再次失敗時維持已暫停. 行程在此期間被結束, 記憶體中的內容遺失, 錄製暫存檔中已寫入的點仍保留.
- 錄製服務在已暫停時仍為前景服務 (上述沒有位置權限的情形除外), 使通知上的 "繼續錄製" 可以直接送達 ([§4.3.2](#sec-4-3-2)); 這時不持有喚醒鎖, 以免長時間暫停時耗電.

## <a id="sec-7-4"></a>7.4 執行緒與同時進行的工作

下載, 錄製與影片製作可以同時進行, 也可以與主 Activity 的各種操作同時進行 (PES §9, §10.4). 各工作依下列規則分配執行緒與資源:

- 路線計算在 `Dispatchers.Default`, 檔案的讀寫在 `Dispatchers.IO`, 皆不在負責畫面的執行緒.
- 錄製服務以一個專用的執行緒依序處理命令, 定位與寫入點, 使點的寫入順序與定位的順序一致. 前景服務, 喚醒鎖, 錄製的通知與定位的要求在負責畫面的執行緒處理. 定位的訂閱先於第一個命令, 使開始錄製後的第一個定位不會遺漏.
- 影片製作服務以一個專用的執行緒持有 OpenGL ES 的環境與編碼器, 貼圖的繪製, 視角的決定與檔案的讀寫同時在 2 至 6 條工作執行緒進行. 全部執行緒的優先順序皆為 `THREAD_PRIORITY_BACKGROUND`, 使製作不拖慢畫面與錄製.
- `DemElevation` 不是執行緒安全的, 每個單位各自建立一個. `MapImageRenderer` 同一時間只繪製一張圖片, 存成圖片與影片的貼圖同時要求時依序進行.
- 硬體編碼器同一時間只有一個使用者. 編碼器無法建立時 (例如被其他 App 佔用), 影片製作以 `ENCODER_FAILED` 失敗.
- 下載服務以 64 KB 的緩衝寫入, 每變動 1% 才更新進度, 使下載不佔用過多的處理器時間.

## <a id="sec-7-5"></a>7.5 錄製的狀態與事件

錄製的狀態之間的轉換如[圖 7-1](#fig-7-1), 各狀態遇到各事件的結果如[表 7-2](#tab-7-2). 狀態的定義依 PES 表 9-1. 已暫停由使用者按 "暫停", 寫入失敗或恢復錄製而來, 停止寫入新的點, 直到使用者按 "繼續錄製" 而 `resume()` 成功. 未儲存的錄製不是 `RecState` 的值, 指行程結束後留在專屬空間的錄製暫存檔 ([§2.2](#sec-2-2)).

> <a id="fig-7-1"></a><small>圖 7-1. 錄製的狀態轉換</small>

```mermaid
stateDiagram-v2
    state "未錄製" as idle
    state "錄製中" as rec
    state "已暫停" as paused
    state "未儲存的錄製" as orphan
    [*] --> idle
    idle --> rec : 錄製, 接續錄製
    rec --> paused : 暫停, 寫入失敗
    paused --> rec : 繼續錄製
    rec --> idle : 結束
    paused --> idle : 結束
    rec --> orphan : Jiudge 被結束
    paused --> orphan : Jiudge 被結束
    orphan --> paused : Jiudge 啟動
    orphan --> idle : 無法讀取
```

> <a id="tab-7-2"></a><small>表 7-2. 錄製的狀態與事件</small>

| 事件 | 未&#8288;錄&#8288;製&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 錄製中 | 已暫停 | 未儲存的錄製 |
|:---|:---|:---|:---|:---|
| 按 "錄製" | 開始新錄製, 轉為錄製中 | 不適用 | 不適用 | 不適用 |
| 按 "接續錄製" 並確認 | 開始接續錄製, 轉為錄製中 | 不適用 | 不適用 | 不適用 |
| 按 "暫停" | 不適用 | 轉為已暫停 | 不適用 | 不適用 |
| 按 "繼續錄製" | 不適用 | 不適用 | 轉為錄製中. 沒有所需的定位權限時維持已暫停 | 不適用 |
| 按 "結束" 並儲存 | 不適用 | 儲存, 轉為未錄製 | 儲存, 轉為未錄製 | 不適用 |
| 按 "結束" 並確認不儲存 | 不適用 | 丟棄, 轉為未錄製 | 丟棄, 轉為未錄製 | 不適用 |
| 點或錄製區段寫入失敗 | 不變 | 轉為已暫停, 告知異常 | 不變 | 不變 |
| 照片的紀錄寫入失敗 | 不變 | 轉為已暫停, 告知異常 | 不變, 不告知 | 不變 |
| 編輯描述或移除照片寫入失敗 | 不適用 | 維持錄製中, 告知原因 | 維持已暫停, 告知原因 | 不適用 |
| 手機的定位功能被關閉 | 不變 | 維持錄製中, 告知異常 | 不變 | 不變 |
| 從最近使用的 App 清單移除 Jiudge | 不變 | 維持錄製中 | 維持已暫停 | 不變 |
| Jiudge 被系統結束, 異常終止, 或手機關機 | 不變 | 轉為未儲存的錄製 | 轉為未儲存的錄製 | 不變 |
| 行程仍在執行而主 Activity 重建 | 不變 | 維持錄製中. 恢復已開啟的路線, 地圖移到現在位置一次 ([§6.2](#sec-6-2)) | 維持已暫停. 恢復已開啟的路線, 地圖不移動 | 不適用 |
| 行程重新執行 | 不變 | 不適用 | 不適用 | 轉為已暫停, 進入地圖畫面時顯示 "未儲存的錄製" 對話框. 無法讀取時轉為未錄製並告知 ([§6.5](#sec-6-5)) |

表中的 "不適用" 表示該狀態下沒有引發該事件的按鍵或對話框.

# <a id="sec-8"></a>8. 外部資料與網路

只有下載服務連線外部的網站 (AD-1). 本章規定下載的來源 ([§8.1](#sec-8-1)), 下載, 驗證與安裝 ([§8.2](#sec-8-2)), 所需空間的計算 ([§8.3](#sec-8-3)), 以及版本的偵測與套用 ([§8.4](#sec-8-4)).

## <a id="sec-8-1"></a>8.1 下載的來源

各項地圖資料的來源如[表 8-1](#tab-8-1). RudyMap 的三項依表中的順序嘗試鏡像站.

> <a id="tab-8-1"></a><small>表 8-1. 地圖資料的來源</small>

| 項&#8288;目&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 下載的檔案 | 來源 |
|:---|:---|:---|
| 底圖 (`basemap`) | `MOI_OSM_Taiwan_TOPO_Rudy.map.zip`, 解壓縮後取 `MOI_OSM_Taiwan_TOPO_Rudy.map` | RudyMap 的鏡像站 |
| 地圖樣式 (`theme`) | `MOI_OSM_Taiwan_TOPO_Rudy_hs_style.zip`, 解壓縮後取 `MOI_OSM.xml` 與圖示資料夾 `moiosmhs_res/` | RudyMap 的鏡像站 |
| 高程資料 (`dem`) | `hgtmix.zip`, 解壓縮後取 `.hgt` 檔 | RudyMap 的鏡像站 |
| 路網資料 (`routing`) | `E120_N20.rd5`, `E120_N25.rd5`, `E115_N20.rd5`, `E115_N25.rd5` | BRouter 網站 |
| 路網資料 (`routing`) | `lookups.dat` | BRouter 的原始碼儲存庫, 版本須與 BRouter 程式庫相同 |

各來源的網址如下, 下載的網址為來源的網址加上檔名:

- RudyMap 的鏡像站依序為 `https://moi.kcwu.csie.org/`, `https://map.happyman.idv.tw/rudy/`, `https://rudymap.tw/v1/`.
- BRouter 網站為 `https://brouter.de/brouter/segments4/`.
- `lookups.dat` 為 `https://raw.githubusercontent.com/abrensch/brouter/v1.7.9/misc/profiles2/lookups.dat`.

## <a id="sec-8-2"></a>8.2 下載, 驗證與安裝

`Downloader` 與 `MapDataInstaller` 依下列規則下載一個項目:

- 連線與讀取的逾時各為 30 秒. 以 `HttpURLConnection` 連線, 不使用第三方的網路程式庫.
- 下載途中連線中斷或讀取逾時, 先等待 5 秒, 再於同一個鏡像站續傳. 連續 3 次皆沒有收到新的內容時, 才改用下一個鏡像站. 斷線後立即改用另一站, 會使已下載的部分作廢 ([§2.10](#sec-2-10)).
- 一個鏡像站無法連線, 回應 HTTP 錯誤, 或依上一項仍無法續傳時, 改用下一個鏡像站, 依 [§2.10](#sec-2-10) 自該站重新下載. 改用時不告知使用者 (PES §3.2). 全部鏡像站皆失敗時, 該項目失敗. 失敗後不自動重試, 由使用者按 "重試" (PES §3.2).
- 失敗的原因取最後一個能建立連線的鏡像站的情形. 全部無法建立連線為 `NET_UNREACHABLE`; 該站回應 HTTP 400 以上的狀態碼為 `HTTP_ERROR`, 代碼為該狀態碼; 連線建立後中斷或讀取逾時為 `NET_INTERRUPTED`; 寫入時空間不足為 `NO_SPACE`.
- 下載完成的大小與回應的 `Content-Length` 不符, 或 `.rd5` 小於 256 KB, `lookups.dat` 小於 4 KB 時, 為 `FILE_CORRUPT`, 刪除 `.part` 與 `.part.meta`, 不改用鏡像站, 重試時重新下載該項目 (PES §3.2).
- 壓縮檔在版本資料夾中解壓縮, 只取表 8-1 所列的項目. 解壓縮以 ZIP 的 CRC 檢查每個項目, 不符或壓縮檔損毀時為 `FILE_CORRUPT`. 解壓縮完成後刪除壓縮檔. 解壓縮途中被結束時, 壓縮檔仍在, 下次從解壓縮重新開始.
- 地圖樣式解壓縮後, 自 `MOI_OSM.xml` 中找出第一個符合 `vYYYY.MM.DD` 的字串, 作為地圖版本寫入清單的 `label` ([§2.4](#sec-2-4)).
- 一個項目的全部檔案驗證完成後, 首次下載與補下載以 `MapDataManifest.commitItem` 寫入清單; 地圖更新在全部項目完成後以 `writePending` 寫入待套用的清單.

## <a id="sec-8-3"></a>8.3 所需空間

開始下載或更新前, 所需空間為各項的下載量與解壓縮後的大小之和, 再乘以 1.1 (PES §3.2, §3.3). 各值依下列方式取得:

- 下載量為各檔案的 `Content-Length`, 以 HTTP `HEAD` 取得 (逾時 15 秒). 續傳時扣除 `.part` 已有的大小.
- 解壓縮後的大小, 由壓縮檔結尾的中央目錄 (central directory) 取得. 以 HTTP `Range` 讀取壓縮檔的最後 64 KB, 找出中央目錄的位置與大小, 必要時再讀取中央目錄的其餘部分, 累計表 8-1 所列項目的未壓縮大小. 不需解壓縮的檔案 (`.rd5` 與 `lookups.dat`) 解壓縮後的大小為 0.
- 網站不支援 `Range` 時, 解壓縮後的大小取隨 App 安裝的估計值, 即底圖為下載量的 1.3 倍, 地圖樣式為 3 倍, 高程資料為 10 倍. 估計值大於這些資料的壓縮比, 使所需空間寧可高估, 不在下載途中空間不足. 中央目錄無法解析, 或大於 4 MB 時, 同樣使用估計值.
- 網站沒有回應 `Content-Length` 時, 該檔案的下載量以 0 計.
- 可用空間為專屬空間所在的儲存裝置的 `StatFs.availableBytes`. 它少於所需空間時為空間不足, 首次下載由 `DownloadScreenState` 判定, 地圖更新由 `MapUpdateState` 判定.
- 大小以十進位顯示, 未滿 1,000 MB 為整數的 MB, 其餘為一位小數的 GB. 所需空間進位, 剩餘空間捨去.

## <a id="sec-8-4"></a>8.4 版本的偵測與套用

`MapUpdateChecker` 依下列規則檢查新版本 (PES §3.3):

- 對每個來源的檔案送出 `HEAD`, 逾時 15 秒, 依鏡像站的順序取第一個成功回應的**版本時刻**. 版本時刻為回應的 `x-amz-meta-mtime` (epoch 秒), 沒有時為 `Last-Modified`. `rudymap.tw` 的檔案存放於 Amazon S3, 它的 `Last-Modified` 為上傳的時刻, 而 `x-amz-meta-mtime` 與其他鏡像站的 `Last-Modified` 相同. 版本時刻因此可以跨站比對; `ETag` 各站不同, 不用於比對.
- 比對的規則見 [§2.4](#sec-2-4) 的 `sources`. 已安裝的項目缺少表 8-1 中後來新增的檔案時, 該項目為有新版. 一個項目的任一檔案全部鏡像站皆無回應時, 該項目為檢查失敗.
- 地圖更新的對話框顯示的新版日期, 為網站的版本時刻以手機的時區換算的日期.

套用依 [§2.4](#sec-2-4) 與 [§4.2.1](#sec-4-2-1) 進行. 套用後, 地點索引元件比對新的底圖, 不符即在背景重建 (AD-12). 舊版的版本資料夾在下次行程啟動時刪除 ([§3.4](#sec-3-4)).

# <a id="sec-9"></a>9. 權限

本章規定各權限依 Android 版本的宣告與要求方式 ([§9.1](#sec-9-1)), 被拒且系統不再詢問的判定 ([§9.2](#sec-9-2)), 以及需要檔案存取權的入口 ([§9.3](#sec-9-3)). 要求的時機由 PES §2.3, §9.2 與 §9.3 規定, 說明的文字見[表 6-3](#tab-6-3). 全部的權限檢查與要求由 `PermissionCoordinator` 進行.

## <a id="sec-9-1"></a>9.1 各權限依 Android 版本的對照

各權限如[表 9-1](#tab-9-1). "已授予的判定" 一欄為檢查的方法.

> <a id="tab-9-1"></a><small>表 9-1. 權限的對照</small>

| PES&nbsp;&#8288;的&#8288;權&#8288;限&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | Android&nbsp;&#8288;版&#8288;本&numsp;&numsp;&numsp; | 宣&#8288;告&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 要求的方式 | 已授予的判定 |
|:---|:---|:---|:---|:---|
| 精確定位 | 全部 | 精確與概略位置 | 系統的權限對話框, 同時要求兩者 | 精確位置已授予. 只有概略位置時為只允許概略位置 |
| 背景定位 | Android 11 以上 | 背景位置 | 說明對話框後以要求權限的呼叫, 由系統直接開啟 Jiudge 的定位權限頁, 回到 Jiudge 時檢查. 系統不再開啟時改開應用程式資訊頁 | 背景位置已授予 |
| 背景定位 | Android 10 | 背景位置 | 說明對話框後以系統的權限對話框要求, 其中有 "一律允許" 的選項 | 背景位置已授予 |
| 背景定位 | Android 9 以下 | 不需要 | 隨精確定位一併授予 | 精確位置已授予 |
| 通知 | Android 13 以上 | 通知 | 系統的權限對話框 | 通知已啟用 |
| 通知 | Android 12 以下 | 不需要 | 不要求; 使用者在系統設定中關閉時同樣顯示通知關閉的 banner | 通知已啟用 |
| 所有檔案存取權 | Android 11 以上 | 所有檔案存取 | 說明對話框後開啟所有檔案存取權的設定頁, 回到 Jiudge 時檢查 | 所有檔案存取已授予 |
| 所有檔案存取權 | Android 10 以下 | 讀寫外部儲存 | 系統的權限對話框 | 寫入外部儲存已授予 |
| 解除電池用量限制 | 全部 | 要求忽略電池最佳化 | 說明對話框後開啟系統的對話框 | Jiudge 已不受電池最佳化限制 |

表中的權限與判定對應下列 Android 的名稱:

- 精確與概略位置為 `ACCESS_FINE_LOCATION` 與 `ACCESS_COARSE_LOCATION`, 背景位置為 `ACCESS_BACKGROUND_LOCATION`, 通知為 `POST_NOTIFICATIONS`.
- 所有檔案存取為 `MANAGE_EXTERNAL_STORAGE`, 以 `Environment.isExternalStorageManager()` 判定, 設定頁為 `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` (帶 Jiudge 的套件名稱).
- 讀寫外部儲存為 `READ_EXTERNAL_STORAGE` 與 `WRITE_EXTERNAL_STORAGE`, 皆以 `maxSdkVersion` 29 宣告; Android 10 另須在 application 宣告 `requestLegacyExternalStorage`, 才能以一般檔案讀寫 Jiudge 資料夾.
- 通知已啟用以 `NotificationManagerCompat.areNotificationsEnabled()` 判定.
- 要求忽略電池最佳化為 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, 以 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 開啟系統的對話框, 以 `PowerManager.isIgnoringBatteryOptimizations` 判定.
- Jiudge 的應用程式資訊頁為 `ACTION_APPLICATION_DETAILS_SETTINGS`.

另宣告不需使用者授予的權限, 即 `INTERNET`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, Android 14 以上的 `FOREGROUND_SERVICE_DATA_SYNC`, `FOREGROUND_SERVICE_LOCATION` 與 Android 15 以上的 `FOREGROUND_SERVICE_MEDIA_PROCESSING` ([§7.2](#sec-7-2)).

## <a id="sec-9-2"></a>9.2 被拒且系統不再詢問的判定

Android 不直接回報 "不再詢問". `PermissionCoordinator` 依下列規則判定:

- 每次以系統的對話框要求一項權限後, 在設定項記錄該權限已要求過 ([§2.7](#sec-2-7) 的 `perm_asked`).
- 權限未授予, 已要求過, 且 `shouldShowRequestPermissionRationale` 為 `false` 時, 判定為被拒且系統不再詢問. 這時不呼叫系統的對話框, 改顯示[表 6-3](#tab-6-3) 權限 "權限被拒且系統不再詢問" 的對話框, 開啟 `ACTION_APPLICATION_DETAILS_SETTINGS`. Android 11 以上的背景定位例外, 只顯示背景定位的說明對話框, 再開啟同一頁.
- 對話框的 {權限名稱} 與 {權限的用途} 依[表 9-2](#tab-9-2) 代入.
- 所有檔案存取權與電池用量限制以系統設定頁或系統的對話框授予, 沒有不再詢問的情形, 每次皆顯示說明對話框.

> <a id="tab-9-2"></a><small>表 9-2. 權限的名稱與用途的文字</small>

| 權&#8288;限&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | Android&nbsp;&#8288;版&#8288;本&numsp;&numsp;&numsp; | 權&#8288;限&#8288;名&#8288;稱&numsp;&numsp;&numsp; | 權限的用途 |
|:---|:---|:---|:---|
| 所有檔案存取權 | Android 10 以下 | 檔案存取權 | Jiudge 需要檔案存取權，才能讀寫規劃路線和錄製軌跡，以及讀取相機拍攝的照片 |
| 精確定位 | 全部 | 精確定位 | Jiudge 需要精確定位，才能顯示現在位置和錄製軌跡 |
| 背景定位 | Android 10 | 背景定位 | Jiudge 需要在背景使用定位，才能在螢幕關閉或切換到其他 App 時繼續錄製 |
| 通知 | Android 13 以上 | 通知 | Jiudge 需要通知權限，才能顯示下載、錄製和製作影片的狀態 |

主 Activity 每次進入 `onResume` 時, `PermissionCoordinator` 重新檢查全部權限, banner 與狀態檢查畫面隨之更新; `MainActivity` 另呼叫 `GpsSource.refreshPermissionState`. 正在等待使用者自系統設定頁返回的要求 (例如開始或繼續錄製時的背景定位), 依返回時的檢查結果繼續或中止 (PES §9.2).

## <a id="sec-9-3"></a>9.3 需要檔案存取權的入口

下列入口在開始前檢查所有檔案存取權 (Android 10 以下為儲存權限), 未授予時依 PES §2.3 要求; 使用者不授予時該操作不進行, 顯示未取得存取權的限時訊息:

- 地圖畫面的 "檔案", 開啟檔案管理畫面.
- 開始錄製與接續錄製 (PES §9.2 的第 1 項).
- 匯入 GPX 檔, 包括檔案挑選器, 開啟與分享三種來源. 其他 App 傳來的檔案先依 [§6.4](#sec-6-4) 保留副本, 授予後才寫入路線子資料夾, 不授予時刪除副本.
- 規劃路線的儲存.
- 匯出 GPX, 分享 GPX, 存成圖片與製作影片, 後者包括製作前的搜尋照片.
- 路線卡上需要讀取路線檔案的操作, 由照片標記開啟照片檢視畫面, 以及編輯照片的描述.

下列情形不要求權限, 未授予時略過, 取得權限後再進行:

- 行程啟動時清除 Jiudge 資料夾的暫存 ([§3.3](#sec-3-3)).
- 行程啟動時刪除先前版本的照片複本. 取得權限後, 主 Activity 下次進入 `onResume` 時刪除 ([§3.1](#sec-3-1)).
- 行程啟動時恢復已開啟的路線 ([§2.8](#sec-2-8)). 取得權限後, 主 Activity 下次進入 `onResume` 時恢復.
- 錄製服務恢復錄製. 錄製暫存檔位於專屬空間, 恢復不需檔案存取權, 位置權限的影響見 [§7.3](#sec-7-3); 恢復後的儲存才依上述規則要求.
- 在相簿中尋找照片與偵測新照片. 沒有權限時照片不顯示, 取得權限後即尋找 ([§5.4.3](#sec-5-4-3)).

內容提供者授予接收的 App 的權限, 只限於分享的單一檔案的讀取 ([§4.3.3](#sec-4-3-3)).

# <a id="sec-10"></a>10. 建置, 部署與維運

本章規定建置 ([§10.1](#sec-10-1)), 安裝與升級時既有資料的轉換 ([§10.2](#sec-10-2)), 以及備份與還原 ([§10.3](#sec-10-3)).

## <a id="sec-10-1"></a>10.1 建置

建置以 Gradle 進行, 專案根目錄有兩個腳本:

- `build.sh` 執行 Kotlin 的格式檢查 (ktlint) 並建置 release 安裝檔, 在安裝檔旁另存一份以版本與 git 提交命名的複本. 參數 `--debug` (`-d`) 改為建置 debug 安裝檔, `--release` (`-r`) 與省略時相同; `--clean` (`-c`) 先清除再建置.
- `install.sh` 以 `adb install -r` 安裝已建置的 release 安裝檔, 再以 `cmd package compile -m speed` 使手機立即編譯它. 參數 `--debug` (`-d`) 改為安裝 debug 安裝檔, 不編譯, `--release` (`-r`) 與省略時相同. 它不建置.

安裝到手機使用與發佈的皆為 release 安裝檔. Android 不編譯 debug 安裝檔, 地圖的繪製因此明顯較慢. 不經 `install.sh` 安裝的 release 安裝檔由 Android 自行決定編譯的時機, 編譯之前地圖較晚出現. 兩種安裝檔以同一個金鑰簽署, 可以互相覆蓋安裝而保留資料.

安裝檔的版本 (`versionName`, `versionCode`) 在 `app/build.gradle.kts` 設定, 每次發佈皆增加 `versionCode`, 使覆蓋安裝成立 (PES §2.2). 建置時把 git 的短提交碼與工作目錄是否有未提交的變更寫入 `BuildConfig`, 顯示於 "關於" 對話框, 寫法見 [§5.15](#sec-5-15).

相依套件以 `gradle/libs.versions.toml` 管理, 版本以該檔為準. 隨安裝檔發佈的程式庫如[表 10-1](#tab-10-1).

> <a id="tab-10-1"></a><small>表 10-1. 第三方程式庫</small>

| 程式庫 | 用&#8288;途&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 授&#8288;權&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; |
|:---|:---|:---|
| AndroidX (`core-ktx`, `activity-compose`, `lifecycle`) 與 Jetpack Compose (`ui`, `material3`) | 介面, Activity 與生命週期 | Apache 2.0 |
| mapsforge (`mapsforge-map-android`, `mapsforge-map-reader`, `mapsforge-themes`) | 地圖繪製, 底圖的讀取 | LGPL 3.0 |
| BRouter (`brouter-core`, `brouter-mapaccess`, `brouter-expressions`, `brouter-util`, `brouter-codec`) | 路線計算 | MIT |
| Material Symbols (通知的小圖示, [§6.7](#sec-6-7)) | 通知的圖示資源 | Apache 2.0 |

本 App 不使用 `androidx.documentfile` 與 `material-icons-extended` ([§6.7](#sec-6-7)), 兩者不列入 `libs.versions.toml` 與 `app/build.gradle.kts`.

`AndroidManifest.xml` 依本文件宣告三個服務與其前景服務類型 ([§7.2](#sec-7-2)), 內容提供者 `ShareProvider` 與其可分享的路徑 ([§4.3.3](#sec-4-3-3)), 主 Activity 的 intent filter ([§4.3.1](#sec-4-3-1)), 查詢相機 App 的 `<queries>` ([§4.3.4](#sec-4-3-4)), 以及權限 ([§9.1](#sec-9-1)). `android:allowBackup` 為 `false`, 使設定項在解除安裝後不會由 Android 的雲端備份還原 (PES §2.2).

## <a id="sec-10-2"></a>10.2 升級時既有資料的轉換

以本版 (0.14.0) 覆蓋安裝先前版本的 Jiudge 時, 既有的資料依下列各節的規則轉換, 不需使用者操作:

- 路線檔案的格式版本 1 至 4, 讀取時轉換, 被重新寫入時才以版本 5 寫成 ([§2.1.3](#sec-2-1-3)).
- `paths/` 中的路線檔案, 由 `PathStore` 依內容分配到 `plans/` 與 `tracks/`; 保存的舊指稱讀取時換為路線指稱 ([§3.1](#sec-3-1)).
- 先前版本的地圖資料位置與版本紀錄, 轉為地圖資料清單 ([§2.4](#sec-2-4), [§3.4](#sec-3-4)).
- 先前版本放在 Jiudge 資料夾的錄製暫存檔, 轉為專屬空間的錄製暫存檔 ([§3.4](#sec-3-4)).
- 先前版本的地點索引刪除, 於地圖繪出後重建 ([§3.4](#sec-3-4)).
- 路線檔案中既有的照片紀錄照原樣沿用, 照片改由相簿中檔名與拍攝時刻皆相同者顯示 ([§5.4.3](#sec-5-4-3)). 這項規則有下列兩個結果, 不因刪除照片複本而改變:
  - 先前版本寫入的 `file` 為複本的檔名, 副檔名一律為 `.jpg`, 重名者另加編號. 它與相簿中的檔名不同時 (原檔的副檔名不是小寫的 `.jpg`, 或複本加過編號), 路線不顯示該照片, 紀錄仍保留.
  - 先前版本自軌跡移除照片時只刪除複本, 紀錄留到檔案下次被寫入. 紀錄仍在而相簿中有該照片時, 路線再次顯示它, 使用者可以再次移除. 更新前尚未儲存的錄製亦同, 錄製暫存檔中的紀錄於恢復後再次顯示, 儲存時寫入路線檔案.
- 先前版本的照片複本, 即 `photos/` 與其全部內容, 於行程啟動時刪除, 不詢問也不告知 ([§3.1](#sec-3-1)). 相簿中的照片與路線檔案不受影響.
- 先前版本的設定項沿用同一個 SharedPreferences 檔, 鍵與值不變 ([§2.7](#sec-2-7)). [§2.7](#sec-2-7) 沒有列出的鍵不讀取, 也不刪除.
- 先前版本的通知頻道刪除 ([§4.3.5](#sec-4-3-5)).

轉換在行程啟動時由 `ProcessStartup` 進行 ([§7.1](#sec-7-1)), 路線檔案的讀取與分配除外, 兩者由 `TraceCodec` 與 `PathStore` 在存取時進行. 轉換途中被結束時, 每一項轉換皆可重複執行. 已轉換者在下次啟動時不符合轉換的條件而略過, 未完成者重新進行.

## <a id="sec-10-3"></a>10.3 備份與還原

備份與還原以複製整個 Jiudge 資料夾進行 (PES §6.5), Jiudge 不另設備份的功能. 備份的範圍為 Jiudge 資料夾的三個子資料夾, 即全部的使用者資料. 路線的照片留在相簿, 不在備份之列, 照片的描述隨路線檔案備份. 專屬空間的資料 (地圖資料, 設定項, 已開啟路線的清單, 規劃草稿, 錄製暫存檔) 不在備份之列, 解除安裝時隨之刪除 (PES §2.2).

還原到另一支手機後, 路線檔案不含絕對路徑與裝置的識別資訊 ([§2.1.1](#sec-2-1-1)), 因此不需轉換即可使用. 照片以檔名與拍攝時刻在該手機的相簿中尋找, 找到時連同描述顯示, 找不到時不顯示而保留紀錄 ([§5.4.3](#sec-5-4-3)). 檔案管理畫面每次開啟時重新掃描, 複製進來的檔案即列出 (AD-5); 摘要快取以路線指稱, 大小與修改時刻判定失效 ([§2.9](#sec-2-9)), 不會顯示舊的摘要.

備份還原到仍安裝較舊版本 Jiudge 的手機時, 該版本不讀取格式版本 5 的路線檔案, 也不改寫它們 ([§2.1.3](#sec-2-1-3)). 更新 Jiudge 後即可使用.

# <a id="sec-11"></a>11. 程式結構

程式的根目錄為 `app/src/main/kotlin/io/github/nexgus/jiudge/`. 其下的目錄與[第 1 章](#sec-1) 的模組對應如下, 只列到模組的層級:

```text
jiudge/
  JiudgeApp.kt, MainActivity.kt   Application 與唯一的 Activity (§1.1, §1.6)
  app/                     LaunchCoordinator, ScreenNavigator (含 StatsTarget 等畫面的型別), PermissionCoordinator
  ui/                      配色, 延伸色彩, 字級, banner, "更多" 選單, 錄製狀態列等共用的 Compose 元件 (§6.7), 訊息文字 Messages (表 6-3, 表 9-2), 距離與時間的寫法 NumberText
  feature/download/        DownloadScreenState 與下載畫面
  feature/map/             MapScreenState, RecordingControl, PhotoLookup, PhotoMarkers, MapUpdateState, OpenedPaths 與地圖畫面 (含按鍵列, 路線卡, 錄製面板, 地點搜尋, 符號說明, 座標卡)
  feature/planning/        PlanEditor 與規劃, 量測的介面
  feature/files/           FileManagerState 與檔案管理畫面, "搜尋照片" 與 "製作影片" 對話框
  feature/stats/           StatsScreenState 與統計畫面, 圖面固定為淺色的設定 (§5.10)
  feature/photo/           PhotoViewerState 與照片檢視畫面, PhotoDescriptionEditor 與 "照片描述" 對話框
  feature/preflight/       PreflightState 與狀態檢查畫面
  feature/transfer/        ImportCoordinator, ExportCoordinator, PathImage
  service/download/        下載服務 (表 1-2 的全部模組)
  service/recording/       錄製服務 (表 1-3 的全部模組)
  service/video/           影片製作服務 (表 1-4 的全部模組)
  core/map/                地圖繪製元件: RudyMapView, ParallelShading, MapCamera, MapProjection, MapImageRenderer, MarkingTheme, LabelOverlay, SymbolIdentifier, SymbolTable, SymbolIcon
  core/overlay/            路線疊圖元件: PathPainter, PathScene, PathOverlayLayer
  core/routing/            路線計算元件: RouteCalculator
  core/elevation/          高程與統計計算元件: DemElevation, SlopeSampler, SlopeScale, TraceStatsCalculator, ElevationGrid, ElevationSource
  core/places/             地點索引元件: PlaceIndex, PlaceIndexBuilder, PlaceIndexStore, PlaceSearch, NearestSettlement, ProfilePlaces
  core/location/           定位元件: GpsSource, HeadingProvider
  core/paths/              路線檔案存取元件: PathStore, TraceCodec, GpxImporter, GpxExporter, 以及 PhotoKey 與 PathPhoto (§4.2.12)
  core/photos/             相簿照片元件: PhotoAlbum, PhotoMedia, PhotoReader, 判定與拍攝時刻的規則 (§5.4.1), 以及 PhotoMark
  core/profile/            剖面圖繪製元件: ProfileChartPainter, ElevationProfileChart
  core/geo/                座標換算工具: CoordinateFormat, Twd97, Twd67, GeoMath
  core/storage/            基礎模組: ProcessStartup 與它的各項工作 (§1.6), AppPaths, JiudgeDirs, SafeWrite, MediaScan, AppSettings, MapDataManifest, MapDataHealth, PathSummaryCache, ShareProvider, openFolder, 共用的型別 (§1.6)
```

目錄之間的引用依 [§1.7](#sec-1-7) 的方向. `feature/` 與 `app/` 可以引用 `service/` 的命令入口, 共享狀態與 [§1.7](#sec-1-7) 另列的模組, 以及 `core/`; `service/` 只引用 `core/`, 以及 `ui/` 的 `Messages` 與數值的寫法 (`NumberText`), 後兩者供通知的文字使用; `core/` 之中, `core/storage/` 與 `core/geo/` 不引用其他目錄.

資源目錄 `app/src/main/assets/` 存放路線計算的設定檔 (`hiking-mountain.brf`, `hiking-mountain-tough.brf`) 與符號的中文名稱對照 (`symbols.json`); `app/src/main/res/` 存放通知的小圖示與 `ShareProvider` 的路徑設定.

# <a id="sec-12"></a>12. 版本歷史

各版的變更如[表 12-1](#tab-12-1), 新版在上.

> <a id="tab-12-1"></a><small>表 12-1. 版本歷史</small>

| 版&#8288;本&numsp;&numsp; | 日&#8288;期&numsp;&numsp;&numsp;&numsp;&numsp;&numsp;&numsp; | 變更內容 |
|:---|:---|:---|
| v0.28 | 2026-12-25 | 依據 PES v0.28 與 UX 規格書 v0.27.<br/><b>新增</b><ul><li>§5.10, 剖面圖曲線之下的疊圖黑底線.</li></ul><b>修改</b><ul><li>表 5-3 與 §5.9, 路線各層的寬度與理由, 以及方向箭頭的尺寸.</li><li>§5.10, 統計數據的上坡與下坡箭頭取陡上坡與陡下坡的色值.</li><li>§5.12.4, 影片中的軌跡, 位置圓圈, 旗桿與推進位置圓點的外圈改為錄製軌跡色.</li><li>§6.7, 種類的線段圖例改為實線.</li><li>§5.15 與 §10.2, 版本號為 0.14.0.</li><li>表 1-1 與表 1-5, `ProfileChartPainter` 與 `PathImage` 依賴的模組.</li></ul><b>刪除</b><ul><li>§5.9, 規劃路線與量測的路線的深淺相間.</li></ul> |
| v0.27 | 2026-12-25 | <b>修改</b><ul><li>§4.2.11 與 §5.10, 拖曳剖面圖的游標時, 游標吸附到手指附近的地點, `ElevationProfileChart` 的 `onMarkTap` 因此改名為 `onMark`.</li><li>§10.2, 本版的版本號為 0.13.1.</li></ul> |
| v0.26 | 2026-12-25 | 依據 MRS v0.8, PES v0.27, UX 規格書 v0.26 與系統架構分析 v0.24.<br/><b>新增</b><ul><li>表 1-1, 表 1-5, §4.2.12 與第 11 章, 相簿照片元件的 `PhotoAlbum` 與 `PhotoReader`, 以及 `PhotoLookup` 與 `PhotoDescriptionEditor`.</li><li>§2.1.2, §2.2, 表 2-3, 表 4-2, 表 4-4, §5.4.5, §5.12.1, §5.12.4, §5.12.5, §6.7, 表 6-2 與 §6.12, 照片的描述, 它的編輯, 以及影片中的顯示.</li><li>§5.4.6, §4.2.11, 表 6-2, 表 6-3 與 §9.3, 製作影片前的照片搜尋.</li><li>§5.4.7, 相簿的行為在實作時須成立的條件.</li><li>§4.7 與表 4-10, 例外的彙整.</li><li>§6.3 的圖 6-1 與表 6-4, 畫面的前往, 離開與切換.</li><li>§6.10, 地圖畫面的狀態與事件.</li><li>§6.11, 下載, 地圖更新, 地點搜尋與匯入的流程.</li><li>§6.12, 各畫面的排列.</li><li>§7.5, 錄製的狀態與事件.</li><li>§5.15, 日期, 時刻, 數字與版本的寫法.</li><li>表 6-3, 訊息的編號.</li></ul><b>修改</b><ul><li>文件開頭, 專屬空間與地點索引改由本文件定義.</li><li>§1, 表 1-1, 表 1-3 至表 1-6, §2 至 §2.3, §2.7, §4.1.2, §4.1.3, §4.2.3, §4.2.7, §4.2.10, §4.2.11, §4.3.4, 表 4-8, §5.4, 表 6-1 與 §6.3, 照片留在相簿, 路線檔案只記錄檔名, 拍攝時刻與描述, 顯示時在相簿中尋找.</li><li>§2.1, §2.1.1, §2.1.3, §2.2, §2.3, §10.2 與 §10.3, 路線檔案的格式版本改為 5.</li><li>§2.2, 表 4-2 與 §7.3, 寫入失敗的紀錄先行寫入, 以及截回不完整的內容.</li><li>§6.1 與 §8.3, 時間橫軸的停用與空間不足的判定.</li><li>表 6-3, M071 與 M135 的內層引號.</li><li>§2 與 §3.4, 專屬空間的組成.</li><li>§2.8 與 §4.2.7, 路線移出地圖時照片檢視畫面的關閉.</li><li>§5.1 與 §6.7, 寫入失敗的判定範圍, 圖示檔案的選用, 以及線段圖例的尺寸.</li><li>§5.10, §4.2.11 與 §6.7, 剖面圖的圖面與坡度色不隨深色模式改變.</li><li>§4.2.11 與表 6-3, 分享失敗的標題, 以及 M121 與 M153 的對話框標題.</li><li>§5.4, 分為 §5.4.1 至 §5.4.7.</li><li>§3.1, §3.3, §3.5, §10.2 與 §10.3, 不再使用照片子資料夾, 備份不含照片.</li><li>表 1-1 至表 1-6 與第 11 章, 影片製作服務, 相簿照片元件與啟動工作的模組, 以及各模組的依賴.</li><li>§4.1.2, §4.2.11 與 §4.2.12, 錄製中的描述與移除無法完成時的結果, 影片製作結果的介面, 以及 `PhotoLookup.refresh`.</li><li>§5.4.5, 已超過上限的描述的修改, 以及 "照片描述" 對話框的關閉.</li><li>§5.12.4, 照片顯示期間隱藏資訊方塊.</li><li>§5.10, §6.7 與 §6.12, 游標的資訊方塊中關閉游標鍵與 "移除" 鍵的位置, 以及圖面外的方塊的高度與捲動.</li><li>§6.12, 圖面的邊距, 照片檢視畫面描述的對齊與分隔線, 以及 "製作影片" 對話框同一列按鍵的對齊.</li><li>表 1-1, 表 1-6, §3.1, §3.5, §4.2.10, §7.1, §9.3 與 §10.2, 啟動時刪除先前版本的照片複本.</li><li>§5.2, 最高速率, 最高與最低海拔, 以及部分結束的時刻的算法.</li><li>§3.4, §4.3.3, §5.13, §8.2 與 §10.1, 所需空間與舊版的關係, 分享失敗的告知, 預填名稱與版本的寫法, 以及改用下載來源時不告知.</li><li>§5.5 與 §5.10, 結果過多的提示, 游標的取樣點, 以及地點名稱的優先順序.</li><li>第 6 章導言, §6.2, §6.4 與第 7 章導言, 隨新增的節修改.</li><li>§6.7, 照片檢視畫面與 "製作影片" 對話框的排列移至 §6.12.</li><li>表 4-9, 表 6-3 與表 9-2, 照片與檔案存取權的錯誤和文字.</li><li>全文, 引用的 PES 表號與 UX 規格書條件.</li></ul><b>刪除</b><ul><li>表 1-5 與 §4.2.7 的 `PhotoStore`, 複本的寫入, 命名與縮小, 以及共用照片複本的規則.</li><li>表 2-1 的 `recId`, §3.2 的錄製識別碼與 §4.2.10 的 `RecordingId`.</li><li>表 2-6 的 `photo_failed_count` 與 `photo_failed_reason`, 以及 §6.5 與表 6-3 中照片未能加入的訊息.</li><li>§5.4 等待照片檔寫完與縮小照片的規則.</li></ul> |
| v0.25 | 2026-12-25 | 依據 PES v0.26, UX 規格書 v0.25 與系統架構分析 v0.23.<br/><b>新增</b><ul><li>表 1-1, §4.2.11, §6.7, 表 6-2 與表 6-3, 路線卡的 "更多" 選單, 包括 "切換去回程", "存成圖片" 與 "製作影片".</li><li>§4.2.11, `FileManagerState` 中 "製作影片" 對話框的介面.</li></ul> |
| v0.24 | 2026-12-24 | 依據 PES v0.25, UX 規格書 v0.24 與系統架構分析 v0.22.<br/><b>修改</b><ul><li>表 1-5, 表 2-5, §4.2.2 與 §4.2.3, 圖片中路線的繪製選項固定, 不讀取設定項, 不使用標示層.</li><li>表 4-3, `start` 的輸入包括匯出的檔名.</li><li>§1.1, 表 1-5, §4.2.2, §4.2.11 與第 11 章, 新增 `PathImage` 與 `ElevationSource`, 圖片由 `PathImage` 產生.</li><li>§5.11, 圖片的版面數值與來源標示的逐字文字.</li><li>表 6-3, 資料來源增加離島高程的提供者.</li></ul> |
| v0.23 | 2026-12-24 | 依據 MRS v0.7, PES v0.24, UX 規格書 v0.23 與系統架構分析 v0.21.<br/><b>新增</b><ul><li>§4.2.4, 表 4-9 與表 6-3, 錯誤代碼 `ROUTE_TOUGH_ONLY` 與 "會經過艱難路線" 的訊息.</li><li>§6.7 與表 6-3, 還沒有錄到軌跡而不能儲存時的說明.</li><li>§3.2, §4.2.11 與表 6-3, 匯出時已有同名檔案的詢問, 自動編號的檔名與 `ExportDialog`.</li><li>§2.1.1, §2.3, §3.2, §4.2.11 與表 6-3, 編輯既有規劃路線後的存檔與另存新檔.</li><li>§2.1, §2.2 與 §2.3, 路線檔案格式版本 4, `pt` 的選填 `t` 與 `wpt`, 以及版本 1 至 3 的轉換.</li><li>§2.8, §2.9, §2.11, §3.1 至 §3.3, §3.5 與 §10.2, 兩個路線子資料夾, 路線指稱, `paths/` 的分配, 檔案已搬移的路線移出地圖, 以及摘要快取版本 2.</li><li>§4.2.11, §4.4, §6.4 與表 6-3, 匯入時選擇種類, `TimeProblem` 與停用原因.</li><li>§4.2.5, §4.2.11, §5.2, §6.1 與表 6-3, 時間與速度依內容計算, `TimeRecord`.</li></ul><b>修改</b><ul><li>§5.3, 表 1-5 與 §4.2.4, 路線只經過使用者指定的艱難路線, 以路網資料的標籤判定.</li><li>§5.3, 一段路線可以含數次計算, 共用 60 秒的時限.</li><li>§2.2, §4.1.2, §4.2.11, §6.5 與表 6-3, 錄製暫存檔無法讀取時告知使用者.</li><li>§2.3, 詢問草稿之前不能進入編輯, 儲存失敗時保留輸入的名稱.</li><li>§4.1.2, §5.1 與 §6.7, 每個錄製區段在收到精度足夠的定位之前皆顯示定位中; 儲存期間不能取消, 可以不儲存; 繼續錄製成功後撤回寫入失敗的結果.</li><li>§4.2.3 與 §5.9, 重複經過三次以上的疊放次序與箭頭的方向, 以及新的路線在坡度計算完成前先以種類的顏色顯示.</li><li>§5.9, 原路折返時, 較大的次數自折返點起算.</li><li>§4.2.2, 使用者查詢符號而地圖無法讀取時每次告知.</li><li>§4.2.7, `exclusivePhotos` 不列出同一錄製識別碼的檔案可能使用的照片.</li><li>§4.2.11, §5.14, §6.8, 表 1-1 與表 6-2, 已開啟的路線重新讀取失敗時保留, 框住路線後重新移動的條件, 以及改名後復原地點的路線指稱.</li><li>§4.3.1, 沒有對應的設定頁時開啟系統設定的首頁.</li><li>§5.6, 符號的搜尋範圍以 dp 計.</li><li>§5.7, WGS84 座標同樣限於地圖資料涵蓋範圍.</li><li>§4.1.1, §7.2 與表 6-3, 查詢下載量與檢查新版的通知沒有取消, 達執行時間的上限時為失敗; 下載畫面在取得下載量之前與失敗後的說明; 地圖更新套用失敗的訊息.</li><li>原 §5.5 至 §5.15 改為 §5.4 至 §5.14, 並修改所引用的 PES 章節.</li><li>表 1-1, 表 1-3, §2.1.2, §2.4, §4.1.2, §7.4 與第 11 章, 隨導引與 `ToughPathDetector` 的刪除修改.</li><li>§2.3 與 §5.2, 規劃與量測的點只能加入與取消, 不再列出移動.</li><li>§4.2.11, `OpenedPaths.shown` 改為提供路線指稱.</li><li>§4.1.2, §4.1.3, §4.2.7, §4.2.11, §4.5, §5.3, §5.4, §5.9, §5.10, §5.12, §6.8, 表 1-1 與表 1-5, 隨內部模型只有各部分的點, 路線指稱與時間的選填修改.</li></ul><b>刪除</b><ul><li>§4.2.11 的 `PlanSegment`, 表 1-1 與表 1-5 的 `PolylineSimplify` 與匯入時的簡化.</li><li>原 §5.4 導引, 表 1-3 的 `Guidance`, 表 4-2 的 `setGuidance`, `reverseGuidance` 與 `endGuidance`, 以及 §4.1.2 與 §4.2.11 中導引的狀態與型別.</li><li>§4.2.3, §5.9 (原 §5.10), §6.7, 表 6-2 與表 6-3 中, 導引的路線的畫法, 對話框, 呼叫與訊息.</li><li>表 1-5 與 §4.2.4 的 `ToughPathDetector`.</li><li>§4.2.11 的 `ShownPath`.</li></ul> |
| v0.22 | 2026-12-24 | 依據 PES v0.23, UX 規格書 v0.22 與系統架構分析 v0.20.<ul><li>刪除空殼畫面. 文件範疇與第 6 章改為畫面的排列由本文件規定.</li><li>§6.7 新增數則 banner 同時存在時的順序.</li></ul> |
| v0.21 | 2026-12-24 | 依據 MRS v0.6, PES v0.22, UX 規格書 v0.21 與系統架構分析 v0.19.<br/><b>修改</b><ul><li>§2.1.2, 較早的版本寫入的 `place` 紀錄視為未知種類, 保留原文.</li><li>表 1-1, 表 1-5, §4.2.6, §4.2.11 與 §5.6, `StatsScreenState`, `ProfilePlaces`, `ProfileMark` 與 `ChartColors` 只處理地點索引的地點.</li><li>§4.2.7, §6.1 與表 6-2, 寫入路線檔案的時機改為移除或復原地點.</li><li>§6.7, 游標不在地點上時, 關閉鍵與數值同列.</li></ul><b>刪除</b><ul><li>§2.1.2, §2.1.3, §2.3, §4.2.11 與表 4-8, `place` 紀錄與 `AddedPlace`.</li><li>§4.2.11, §5.6, §5.11, §6.1 與表 6-3, 自行加入地點與地點改名的操作, 位置規則, 圖釘與訊息.</li></ul> |
| v0.20 | 2026-12-24 | 依據 PES v0.21, UX 規格書 v0.20 與系統架構分析 v0.18.<br/><b>新增</b><ul><li>表 1-6 的 `openFolder`, §4.3.1 開啟匯出子資料夾的做法, 以及表 6-3 "開啟位置" 與無法開啟資料夾的訊息.</li></ul><b>修改</b><ul><li>§4.2.11 與 §5.3, 規劃與量測的按鍵固定, 只在末端加入與取消點. 量測一律由沒有任何點開始.</li><li>§4.3.1 影片完成的通知改為開啟資料夾. §4.3.3 內容提供者只提供分享的 GPX 檔.</li><li>§5.4 與 §4.2.11, 導引只判定剩餘距離與抵達.</li><li>§5.10 編輯與量測中總距離的位置.</li><li>§5.15 與 §4.2.2, 單擊在放開手指時立即通知. 啟動後的第一個定位不移動地圖.</li><li>§10.2 沒有列出的設定鍵的處理.</li></ul><b>刪除</b><ul><li>表 2-5 的 `deviation_alert`, `hint_slope_shown` 與 `hint_hide_buttons_shown`.</li><li>表 4-6 的 `guidance_alert` 與 `guidance_back`.</li><li>§4.2.3 準心的判定, 以及 §5.10 準心對準點與移動中的點的畫法.</li><li>§4.2.11 中, 移動, 插入與移除中間的點, "量測到此" 及恢復已移除的地點的函數.</li><li>表 6-3 中上述各項, 暫停的確認, 坡度與隱藏按鍵的提示的訊息.</li></ul> |
| v0.19 | 2026-12-24 | <ul><li>表 1-5 新增 `ParallelShading`.</li><li>§4.2.2 `RudyMapView` 新增 `drawnListener`.</li><li>§5.10 新增圖磚繪製的先後與地形陰影的計算.</li><li>§3.4, §4.2.6, §7.1 與 §10.2, 地點索引於地圖繪出後才檢查.</li><li>§10.1 兩個腳本預設使用 release 安裝檔, 安裝後立即編譯, 新增參數 `--debug`.</li><li>第 11 章的 `core/map/` 新增 `ParallelShading`.</li></ul> |
| v0.18 | 2026-12-24 | 依據 PES v0.20, UX 規格書 v0.19 與系統架構分析 v0.17.<ul><li>表 2-5 新增設定項 `show_trails_on_top`, 並於 §6.2 還原.</li><li>§4.2.2, §4.2.3 與 §5.10, 標示層改由步道在上開關決定, 與坡度開關無關. `PaintOptions` 新增 `trailsOnTop`.</li><li>§6.7 新增圖示 `ic_trails_on_top` 的尺寸.</li><li>§5.15 與 §6.7, 橫式的卡片, banner 與框住路線的範圍, 以及限時訊息, 改以右下角落按鍵的實際寬度留白.</li><li>§6.7, 橫式的右下角落按鍵不伸入狀態列.</li></ul> |
| v0.17 | 2026-12-23 | <b>新增</b><ul><li>表 1-1 的 `RecordingControl` 與 `PhotoMarkers`, 表 1-3 的 `RecordingServiceWork` 與 `RecordingNotifier`.</li><li>§4.1.2 命令的處理順序, `RecordingStatus` 的 `recId`, `recoveryChecked` 與 `ends`, 結果的 `guidanceEnded`.</li><li>§4.2.11 錄製, 導引與照片的型別與介面.</li><li>§4.3.5 錄製服務的通知的更新與移除.</li><li>§6.5 未儲存的錄製與已開啟路線恢復的先後, 由通知繼續錄製的做法.</li><li>§6.7 錄製狀態列, 錄製面板, 角落按鍵的分欄, "導引" 對話框與照片檢視畫面的版面.</li><li>表 6-3 開始或接續錄製失敗的對話框.</li></ul><b>修改</b><ul><li>表 1-1, 表 1-3 與表 6-2, 結束導引與放回原檔的模組.</li><li>§2.2 與表 4-2, 恢復的檢查, 以及無法成為前景服務時的結果.</li><li>§4.2.7 與 §5.5, 移除照片與加入照片的規則.</li><li>§5.1 點的寫入, §5.4 導引與偏離的判定.</li><li>§5.15 與 §6.2, 看不到現在位置, 以及主 Activity 於已暫停時重建的情形.</li><li>§6.5 儲存失敗與 "不儲存" 的確認取代 "結束錄製" 的對話框.</li><li>§6.7 異常時不顯示定位的精度.</li><li>§7.4 專用執行緒處理的工作.</li><li>表 9-1 與 §9.2, Android 11 以上直接開啟定位權限頁.</li><li>表 6-3 抵達時的通知, 移除照片失敗與未儲存的錄製的文字.</li><li>第 11 章, `service/` 可以引用 `ui/` 的文字與數值寫法.</li></ul> |
| v0.16 | 2026-12-23 | 依據 PES v0.19, UX 規格書 v0.18 與系統架構分析 v0.16.<ul><li>出發前檢查改名為狀態檢查, 設定項 `preflight_auto_shown` 與程式的識別字不變.</li><li>表 1-2, §6.1, §6.7 與表 6-3, 狀態檢查畫面與地圖更新對話框顯示更新的進度, 並可取消更新與套用新版.</li><li>§6.1, 更新失敗或取消時, 地圖更新的對話框隨之關閉.</li></ul> |
| v0.15 | 2026-12-23 | 依據 PES v0.18, UX 規格書 v0.17 與系統架構分析 v0.15.<br/><b>新增</b><ul><li>§4.2.3 `PathScene`, `SlopeSource`, `PathPoint`, `ProvisionalLink`, 重複經過次數, 準心判定與照片合併的介面.</li><li>§4.2.4, §4.2.5, §4.2.7, §4.2.10 與 §4.2.11, `ToughPathDetector`, `RunningTotals`, `scan`, `targetFor`, `rev`, `ShareProvider`, 規劃, 檔案管理, 統計, 匯入與匯出的介面.</li><li>§2.1.2 與 §2.1.3, 損毀與超出值域的紀錄, 識別碼與照片檔名的檢查, 舊版路段端點的處理.</li><li>§3.1 舊資料夾中檔案的指稱, §3.2 照片複本的預設檔名與匯出檔名開頭的句點.</li><li>§4.4 與 §4.5, GPX 的文字編碼, 外部實體與控制字元.</li><li>§6.1 檔案管理畫面的清單與統計畫面的地點增減, §6.7 路線計算中的顯示, 統計與檔案管理畫面的版面, 編輯與量測中 banner 與資訊列的位置, 路線的圖例.</li><li>表 6-3 輔助文字與朗讀文字兩種載體, 清除輸入欄與 "+", "−" 按鍵的朗讀文字.</li><li>表 8-1 路網資料的 `E115_N20.rd5` 與 `E115_N25.rd5`, §8.4 缺少新增檔案時為有新版.</li></ul><b>修改</b><ul><li>§4.2.3 `PathPainter` 與 `PaintedPath`, §4.2.2 `PathOverlayLayer` 取代地名圖層.</li><li>§4.2.6, §4.2.9 與 §4.2.11, `ProfilePlaces`, 剖面圖與匯入介面的參數與型別.</li><li>§2.3, §2.9 與 §2.12, 草稿的刪除, 摘要快取的掃描與待匯入副本的處理.</li><li>§3.2, §4.2.7 與表 4-4, 名稱未改變或只改變大小寫時的儲存, 原檔無法刪除時的處理, 接續錄製期間停用原檔的地點增減.</li><li>§4.3.1 與 §6.4, 匯入的時機, 副本與檔案挑選器的流程; §9.3 拒絕授予時刪除副本.</li><li>§5.3 路線計算的失敗判定與規劃編輯的規則.</li><li>§5.2, §5.6 與 §5.11, 時間橫軸的曲線, 刻度, 游標資訊方塊的位置與版面數值.</li><li>§5.5 照片併入標記與解碼取樣, §5.10 重複經過, 箭頭, 接縫, 旗幟與標記的規則.</li><li>§6.8 與表 6-2, `setMapStatus`, 開啟路線後的框住, 地點增減後的呼叫.</li><li>§6.5 對話框於主 Activity 每次建立後排定, 地圖資料改變後再次詢問草稿.</li><li>§6.7 按鍵列的分列與列高.</li><li>§5.10 準心對準終點時總距離的位置, 編輯與量測尚未加入任何點時其他路線變淡, §5.15 框住路線的邊距與時機.</li><li>§6.9 畫面上的引號一律為「」.</li><li>表 6-3 名稱重複改為顯示於名稱欄下方, "選擇路線" 對話框增加 "取消".</li><li>表 1-1, 表 1-5 與第 11 章的依賴與模組.</li><li>§2.4 路網資料的來源檔數.</li></ul> |
| v0.14 | 2026-12-23 | 依據 PES v0.17, UX 規格書 v0.16 與系統架構分析 v0.14.<br/><b>新增</b><ul><li>表 1-1, 表 1-2 與表 1-5 的模組, 包括 `MapUpdateState`, `DownloadWork`, `RemoteFiles`, `VersionDirs`, `MapProjection` 與 `NearestSettlement`.</li><li>§4.2.2 `RudyMapView` 的完整介面, 地圖的手勢與疊圖的方式.</li><li>§3.4 已下載檔案的紀錄, 以及先前版本的圖磚快取的刪除.</li><li>§5.7 候選的取得規則, §5.6 鄰近的行政區與選擇結果時的縮放.</li><li>§5.10 圖磚快取, 地名的版面與選擇的地點的名稱, §6.7 下載畫面, 出發前檢查畫面與地圖畫面的尺寸.</li><li>§5.15 台灣本島全圖的範圍, 啟動後的第一個定位與旋轉的門檻.</li><li>§6.3 地圖畫面在其他畫面之下時保留.</li><li>表 6-3 定位資訊, 座標格式與資料來源的文字.</li></ul><b>修改</b><ul><li>§8.4 版本時刻的取得, 使各鏡像站的版本可以比對; §2.4 與 §3.4 隨之修改.</li><li>§8.2 與 §2.10, 下載中斷時先在同一個鏡像站續傳.</li><li>§2.7 與 §6.3, 首次下載於畫面關閉後才完成時的出發前檢查.</li><li>§4.2.6 搜尋不再傳入現在位置, 狀態增加 `Idle`.</li><li>§4.2.8, §5.1 與 §9.2 定位的訂閱與朝向的計算.</li><li>§5.2 高程資料檔遺失時為無法讀取.</li><li>§1.7 與第 11 章, 服務可引用 `Messages`.</li><li>表 5-4 方向扇形的張角依朝向誤差而定, 並補上陰影與不畫精度圓的條件.</li><li>§5.8 底圖無法讀取時的座標範圍.</li><li>§6.7 按鍵列, 卡片與地點搜尋改為自訂的元件.</li></ul> |
| v0.13 | 2026-12-23 | 依據 PES v0.17, UX 規格書 v0.16 與系統架構分析 v0.14.<br/><b>新增</b><ul><li>§1.6 與第 11 章, 共用型別與訊息文字的位置.</li><li>§4.2.9 座標換算, 距離與折線計算的介面.</li><li>§6.7 banner, 對話框, 限時訊息與名稱輸入欄的尺寸與行為.</li><li>表 9-2 權限的名稱與用途的文字.</li><li>§4.2.10 `ProcessStartup`, `RecordingId`, `JiudgeDirs` 與 `AppSettings` 的介面.</li><li>§6.9 數則限時訊息的顯示順序.</li><li>§10.1 停用 Android 的雲端備份.</li></ul><b>修改</b><ul><li>§4.2.6, §4.2.9 與 §4.2.11, 座標的輸入改為回傳全部的解讀, 使二度分帶的每一種解讀皆可列出 (PES §4.4).</li><li>§3.2 匯出檔名的長度上限.</li><li>§3.3 與 §3.4, 升級途中被結束或讀取失敗時的處理, 以及使用中版本的定義.</li><li>§2.7, §2.11, §4.2.1 與 §4.3.5 的值域與失敗的處理.</li></ul> |
| v0.12 | 2026-12-23 | 依據 PES v0.16, UX 規格書 v0.15 與系統架構分析 v0.13.<br/><b>新增</b><ul><li>表 4-2 的 `checkPhotos()` 與 `PhotoWatcher.checkNow()`.</li><li>§4.2.11 介面所用的資料型別.</li><li>§5.13.5 製作時間的判定條件, §4.1.3 製作進度涵蓋的步驟.</li></ul><b>修改</b><ul><li>§4.3.4 與 §5.5, 照片依存入它的 App 判定, 並以三個時機查詢.</li><li>表 1-1, 表 1-3 與 §10.1 隨上列各項修改.</li></ul><b>刪除</b><ul><li>§5.5 每 30 秒的查詢.</li><li>§4.2.11 沿用先前版本的呼叫形式的規定, 改為完整的宣告.</li></ul> |
| v0.11 | 2026-12-22 | 依據 PES v0.15, UX 規格書 v0.14 與系統架構分析 v0.12.<br/><b>新增</b><ul><li>§7.3, §4.1, 表 4-2 與表 4-5, 沒有位置權限時恢復與繼續錄製的做法, 以及 `RecordingStatus.foreground` 與 `ResumeDenied`.</li><li>§4.2.7 與表 4-4, 共用錄製識別碼時保留其他檔案使用的照片複本, 新增 `exclusivePhotos` 與 `removePhoto`.</li><li>表 2-6 的 `video_active` 與表 4-9 的 `INTERRUPTED`, 影片製作途中行程被結束時判定為失敗.</li><li>§5.5, 儲存前的最後一次照片查詢.</li><li>§5.3 與表 6-3, 由現在位置開始量測而附近沒有路網時的判定與訊息.</li></ul><b>修改</b><ul><li>§6.3 與表 6-2, 自檔案管理畫面接續錄製後回到地圖畫面.</li><li>§4.6, 寫入失敗的載體改為對話框, `STATS_FAILED` 的原因文字改為符合實際的原因.</li><li>表 1-1 啟動協調模組的職責, §6.2 還原的照片開關.</li><li>表 1-4, 表 1-6, §2.1.2, §2.2, §2.11, §3.2, 表 4-3, §4.2.10, §4.3.2, §4.3.4, §6.5, 表 6-3, §7.1, 第 9 章隨上列各項修改.</li></ul> |
| v0.10 | 2026-12-22 | 依據 MRS v0.5, PES v0.14, UX 規格書 v0.13 與系統架構分析 v0.11. 起點與終點改為旗幟, 新增旗幟的尺寸與方向的判定, 刪除合一標記; 影片新增旗幟與指北針, 寫明文字方塊的位置與字級, 片尾範圍的上緣改為 410 像素; 圖片與影片的來源標示改為規定列出的來源, 文字於實作時決定; 影片製作的結果可顯示於鎖定畫面, 並於使用者回到 Jiudge 時呈現; 貼圖縮放的基準改為 1,093 m. 修改表 1-4, §2.11 (表 2-6), §4.3.5, §5.10 (表 5-4), §5.12, §5.13, §5.13.2, §5.13.3, §5.13.4, §5.13.5, §6.5 與 §6.9. |
| v0.9 | 2026-12-22 | 依據 MRS v0.5, PES v0.13, UX 規格書 v0.12 與系統架構分析 v0.10. 影片的長度可設定為 30 至 60 秒, 預設 45 秒, 不含照片; 片頭的錄製軌跡在移動前淡出, 推進段只畫已走過的部分; 鏡頭距離不隨影片長度改變, 坡面側對鏡頭的代價提高. 修改 §4.1.3 (表 4-3), §4.2.11, §5.13.1, §5.13.2 (表 5-5), §5.13.4, §5.13.5 與表 6-3. |
| v0.8 | 2026-12-21 | 依據 PES v0.12, UX 規格書 v0.11 與系統架構分析 v0.9. 影片的視角改為依軌跡與地形選擇, 使位置與前方的路線看得見, 陡下坡時由側前方回看坡面; 貼圖改為三張不含文字的地形圖, 山頭的名稱另外畫出; 前方的路線改為軌跡淡藍. 新增模組 `VideoCameraPlanner` 與表 5-5, 表 5-6, §5.13 分為 §5.13.1 至 §5.13.5; `MapImageRenderer.render` 新增 `tilePx` 與 `TEXTURE`, 刪除 `FULL`; 新增來源標示的文字. 修改表 1-4, §2.6, §4.1.3, §4.2.2, §4.2.6, §5.12 與 §5.13. |
| v0.7 | 2026-12-21 | 依據 PES v0.11, UX 規格書 v0.10 與系統架構分析 v0.8. 坡度開關開啟時的斷面改為邊線, 分隔線與加寬的核心, 合併過短的坡度分段, 不疊標示層; 方向箭頭一律為單一的 V 形; 剖面圖的曲線加粗且不填色. 刪除跟隨, 新增定位鍵與錄製中地圖移動的判定規則. 照片檢視畫面只列出所點選的標記代表的照片, `PhotoGroup` 改為列出照片. 修改表 1-1, §4.2.2, §4.2.3, §5.2, §5.5, §5.10 (表 5-3), §5.11, §5.15, 表 6-1, §6.2, §6.3, §6.8 與表 6-2. |
| v0.6 | 2026-12-21 | 依據 PES v0.10, UX 規格書 v0.9 與系統架構分析 v0.7. 照片標記改為縮圖並依畫面距離合一, 新增 `PhotoGroup` 與 `PhotoStore.thumbnail`; `show_photo_markers` 改為照片開關的設定; 新增坡度開關圖示的尺寸, 點選的判定順序, 以及畫面旋轉後重新框住的規則. 修改表 1-1, §2.7 (表 2-5), §4.2.3, §4.2.7, §5.5, §5.9, §5.10 (表 5-4), §5.15, §6.2, §6.7, 表 6-2, 表 6-3 與 §9.3. |
| v0.5 | 2026-12-21 | 依據 PES v0.9, UX 規格書 v0.8 與系統架構分析 v0.6. 新增設定項 `show_photo_markers`, `PaintOptions.photoMarkers`, `photoRemoved` 命令, 以及照片的檢視規則; 起點與終點標記同大, 合一的判定改為 28 dp; 總距離與剖面圖的地點名稱改由數個位置中選擇. 修改表 1-1, §2.1.2, §2.7 (表 2-5), §4.1.2 (表 4-2), §4.2.3, §4.2.11, §5.5, §5.9, §5.10 (表 5-4), §5.11, 表 6-1, 表 6-2, 表 6-3 與 §9.3. |
| v0.4 | 2026-12-21 | 依據 PES v0.8, UX 規格書 v0.7 與系統架構分析 v0.5. 路線改為置中疊在步道上, 新增標示層與上下切換. 新增模組 `MarkingTheme` 與 `LabelOverlay`; 修改 §1.5, §4.2.2, §4.2.3, §4.2.11, §5.3, §5.9, §5.10 (表 5-3), §5.12, 表 6-2, 表 6-3 與第 11 章. |
| v0.3 | 2026-12-21 | 依據 PES v0.7, UX 規格書 v0.6 與系統架構分析 v0.4. 新增選擇中的路線的介面與畫法. 修改 §4.2.3 與 §5.10 (表 5-3). |
| v0.2 | 2026-12-21 | 依據 MRS v0.4, PES v0.6, UX 規格書 v0.5 與系統架構分析 v0.3. 接收 PES 與 UX 規格書移出的門檻, 時間, 尺寸與訊息文字. 新增 §6.9 與表 5-1, 表 5-2, 表 5-4, 表 6-3, 原表 5-1 改為表 5-3; 修改 §4.6, 第 5 章導言, §5.1 至 §5.4, §5.6, §5.10 至 §5.13, §5.15 與 §6.7. 影片的 3D 地形高度改為實際海拔的 1.5 倍, §5.13 初擬影片的呈現手法, 並依使用者選擇的照片製作 (表 1-1, §4.1.3, §4.2.11, §5.13, 表 6-3), 刪除 20 張的上限; §5.12 規定圖片的區塊順序. 修正 §5.11 縱軸的上下限, 使其與 PES §8.2 一致. |
| v0.1 | 2026-12-20 | 初版, 依據 MRS v0.3, PES v0.5, UX 規格書 v0.4, 系統架構分析 v0.2. |
