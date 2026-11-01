# Resume Storage Reconciliation Plan

## Purpose

Supabase Storage aur MySQL alag systems hain. Resume upload ke waqt Supabase object save ho sakta hai, lekin MySQL metadata save fail ho sakta hai. Isse orphan Storage object ban sakta hai. Ulta, object delete ya unavailable ho jaaye to MySQL mein broken metadata reference reh sakta hai.

## Reconciliation cases

### 1. Storage object exists, metadata row missing

- Supabase Storage ke `student-resumes` bucket ko paginated scan karo.
- Har object ka storage key `student_resume_versions.storage_key` se match karo.
- Metadata row na milne par object ko orphan candidate mark karo.
- Candidate ko turant delete mat karo.
- Object kam-se-kam 24 hours purana ho tabhi cleanup ke liye eligible ho.

### 2. Metadata row exists, Storage object missing

- MySQL metadata ka storage key Supabase bucket mein check karo.
- Object missing ho to resume ko broken-reference issue ke roop mein log karo.
- Is situation mein metadata row ya immutable resume history ko automatically delete mat karo.
- Operational review ke liye issue count aur affected resume version IDs report karo.

### 3. Active selection points to an invalid version

- `student_resume_selections.resume_version_id` ko resume metadata table se match karo.
- Selection missing version ko point kare to ise alert/report karo.
- Kisi doosre version ko bina student action ke active mat banao.

## Safe cleanup rules

- Pehla run dry-run mode mein ho: sirf candidates aur counts report kare.
- Actual deletion sirf 24-hour grace period ke baad ho.
- Delete se pehle dobara verify karo ki metadata row ab bhi missing hai.
- Har run idempotent ho: repeat run se valid objects affect na hon.
- Cleanup result mein scanned, orphan candidate, deleted aur failed counts record karo.
- Storage API failure par cleanup rok do; incomplete scan ke baad deletion mat karo.

## Future implementation

- Scheduled Spring job ko separate reconciliation service mein implement karo.
- Storage listing/deletion ke liye existing server-side Supabase client use karo.
- Page through Storage results; bucket ko ek baar mein memory mein load mat karo.
- Cleanup actions aur failures ko application logs mein record karo.
- Job ke integration tests mein dry-run, missing-object aur orphan-object cases cover karo.

## Current scope

Day 7 mein reconciliation behavior plan kiya gaya hai. Scheduled job abhi implement nahi hai.