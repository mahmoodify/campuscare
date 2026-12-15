import type { IssueType } from '@/api/types';

const ISSUE_TYPES: string[] = ['BROKEN', 'MISSING'];
export const COMMENT_MIN = 3;
export const COMMENT_MAX = 200;

export interface FieldError {
  field: string;
  message: string;
}

/** Client-side check of the report form. The backend validates again; this gives instant feedback. */
export function validateReportInput(input: {
  inventoryItemId?: string | null;
  issueType?: IssueType | null;
  comment?: string | null;
}): FieldError[] {
  const errors: FieldError[] = [];
  if (!input.inventoryItemId) errors.push({ field: 'inventoryItemId', message: 'Choose the item that has a problem.' });
  if (!input.issueType || !ISSUE_TYPES.includes(input.issueType)) {
    errors.push({ field: 'issueType', message: 'Choose what is wrong: broken or missing.' });
  }
  const comment = (input.comment ?? '').trim();
  if (comment.length > 0 && comment.length < COMMENT_MIN) {
    errors.push({ field: 'comment', message: `The note must have at least ${COMMENT_MIN} characters, or leave it empty.` });
  }
  if (comment.length > COMMENT_MAX) {
    errors.push({ field: 'comment', message: `The note can have at most ${COMMENT_MAX} characters.` });
  }
  return errors;
}

export function validateLogin(email: string, password: string): FieldError[] {
  const errors: FieldError[] = [];
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
    errors.push({ field: 'email', message: 'Enter a valid email address.' });
  }
  if (password.length === 0) errors.push({ field: 'password', message: 'Enter your password.' });
  return errors;
}
