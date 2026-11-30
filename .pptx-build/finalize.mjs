import fs from 'node:fs/promises';
import path from 'node:path';
import {finalizePresentation} from '/Users/Admin/.codex/plugins/cache/openai-primary-runtime/presentations/26.1025.11240/skills/presentations/container_tools/artifact_tool_utils.mjs';
const root='/Users/Admin/Desktop/课程作业/javaEE/课程设计';
const skill='/Users/Admin/.codex/plugins/cache/openai-primary-runtime/presentations/26.1025.11240/skills/presentations';
const final=path.join(root,'交付文件/AI模拟面试与能力提升平台_课程设计规划方案_15页.pptx');
const result=await finalizePresentation({workspaceDir:root,candidatePath:path.join(root,'.pptx-build/candidate.pptx'),finalPath:final,pythonExecutable:'/Users/Admin/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/bin/python3',integrityValidatorPath:path.join(skill,'container_tools/inspect_presentation_package_integrity.py'),layoutValidatorPath:path.join(skill,'container_tools/inspect_presentation_layout_geometry.py'),layoutArgs:['--expected-slide-size-emu','12192000,6858000','--validate-bullet-geometry','--validate-heading-fit',...[2,3,5,6,7,10,11,12,13,14].flatMap(n=>['--require-native-table-slide',String(n)])],explicitTotalSlideCount:15,requiredNativeTableOwnerSlides:[2,3,5,6,7,10,11,12,13,14],requiredNativeChartOwnerSlides:[9],materializeLiteralChartWorkbooks:true,fontPolicy:{basis:'design',families:['Hiragino Sans GB']},verifyArtifactToolImport:true,receiptPath:path.join(root,'.pptx-build/validation.json')});
console.log(JSON.stringify(result,null,2));
