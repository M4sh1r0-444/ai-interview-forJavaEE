import fs from 'node:fs/promises';
import {PresentationFile,FileBlob} from '@oai/artifact-tool';
const p = await PresentationFile.importPptx(await FileBlob.load('/Users/Admin/Library/Containers/com.tencent.xinWeChat/Data/Documents/xwechat_files/wxid_qbm26gpunjud22_5806/temp/drag/AI模拟面试与能力提升平台_课程设计答辩_优化版.pptx'));
const dir='/Users/Admin/Desktop/课程作业/javaEE/课程设计/.pptx-build/source';
for (let i=0;i<p.slides.items.length;i++) {const b=await p.export({slide:p.slides.items[i],format:'png',scale:1}); await fs.writeFile(`${dir}/slide-${String(i+1).padStart(2,'0')}.png`,new Uint8Array(await b.arrayBuffer()));}
console.log('rendered',p.slides.items.length);
