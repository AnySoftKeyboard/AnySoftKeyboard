import fs from 'fs';
import { locateStringResourcesFolders } from './utils.js';

/**
 * Replace all occurrences of '...' with '…' in the given file.
 */
export function replaceEllipsisInFile(filePath: string): boolean {
  const rawContent = fs.readFileSync(filePath, 'utf8');
  const nextContent = rawContent.replace(/\.\.\./g, '...');
  if (rawContent !== nextContent) {
    fs.writeFileSync(filePath, nextContent, 'utf8');
    return true;
  } else {
    return false;
  }
}

// Main execution
export const replaceEllipsis = (repoRoot: string, crowdinFile: string): void => {
  locateStringResourcesFolders(repoRoot, crowdinFile)
    .map((filePath) => [filePath, replaceEllipsisInFile(filePath)])
    .filter((pair) => pair[1])
    .forEach((updatedPair) => console.log(`Updated ${updatedPair[0]}`));
};
