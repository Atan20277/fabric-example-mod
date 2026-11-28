The Mirror v2 - สรุปเปลี่ยนแปลง (ไทย)

- MirrorReflection.java: ทำ real-time reflection จริง ด้วยการ render โลกอีกรอบจากมุมกล้องที่สะท้อนผ่านระนาบกระจก
  วาดลง framebuffer แยก แล้วฉายกลับมาบนผิวกระจกแบบ screen-space (เห็นบล็อก/มอบ/เวลาในเกมจริง)
  -> หนักเครื่องตามที่ขอ (เรนเดอร์โลกซ้ำ 1 รอบ/เฟรมเมื่อมีกระจกในระยะ)
- คืนกลางคืน ถ้าจ้องกระจกเกิน ~2.5 วิ -> ร่างในกระจกจะไม่เลียนแบบท่าเราอีกต่อไป บิดเบี้ยว สั่น กระตุกแรงขึ้นเรื่อยๆ
  ยิ่งใกล้เที่ยงคืน และค่อยๆ "คืบ" เข้าใกล้กระจกมากขึ้นตามเวลาที่จ้อง (MirrorReflection.renderDemon)
- ตอนร่างปีศาจโผล่ ผู้เล่นจริงจะถูกซ่อนจากมุมมองคนอื่น (WorldRendererMixin) แล้วร่างบิดเบี้ยวแทนที่ในกระจก
- MirrorBlockEntityRenderer: เพิ่มข้อความเลือด "แก / ปีศาจ / ฆาตกร / ไอฆาตกร" เขียนเอียงๆ กระพริบบนกระจก
  ความถี่/จำนวนบรรทัดเพิ่มตามเวลาที่จ้องและความใกล้เที่ยงคืน

ข้อควรรู้ก่อนคอมไพล์:
- เขียนด้วย mapping ชื่อ (Yarn) อิง MC 1.21.1 ของเดิมที่ม็อดใช้ (Fabric API รุ่นที่รองรับ WorldRenderEvents, FabricBlockEntityTypeBuilder)
- ยังไม่ได้คอมไพล์จริงในเครื่องนี้ (ไม่มี Gradle/เน็ตในแซนด์บ็อกซ์) จุดที่เสี่ยงต้องเช็คตอน build:
  1) GameRenderer#getFov / renderWorld ชื่อ method อาจต่างเล็กน้อยคนละ mapping version -> ถ้า error ตรง accessor mixin ให้เช็คชื่อ method จริงใน MC 1.21.1
  2) SimpleFramebuffer / WorldRenderer#render signature ต้องตรงกับเวอร์ชันที่ใช้ compile
  3) TextRenderer#draw overload (มีหลายตัว) เช็คพารามิเตอร์ให้ตรง
- ถ้า build error ส่ง log มาได้เลย แก้ให้ตรงจุด
