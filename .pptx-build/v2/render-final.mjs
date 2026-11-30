import fs from 'node:fs/promises';
import {PresentationFile,FileBlob} from '@oai/artifact-tool';
const root='/Users/Admin/Desktop/课程作业/javaEE/课程设计';
const p=await PresentationFile.importPptx(await FileBlob.load(`${root}/交付文件/AI模拟面试与能力提升平台_规划方案_图示优化版_15页.pptx`));
await fs.mkdir(`${root}/.pptx-build/v2/final-renders`,{recursive:true});
for(let i=0;i<p.slides.items.length;i++){
 const b=await p.export({slide:p.slides.items[i],format:'png',scale:1});
 await fs.writeFile(`${root}/.pptx-build/v2/final-renders/slide-${String(i+1).padStart(2,'0')}.png`,new Uint8Array(await b.arrayBuffer()));
}
console.log(`Rendered ${p.slides.items.length} final slides`);
