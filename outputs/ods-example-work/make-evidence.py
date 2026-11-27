from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

base = Path(__file__).parent
font_file = 'C:/Windows/Fonts/malgun.ttf'
font = ImageFont.truetype(font_file, 20)
small = ImageFont.truetype(font_file, 16)
title = ImageFont.truetype(font_file, 27)
for failed, filename in [(False,'evidence-login.png'),(True,'evidence-failure.png')]:
    image = Image.new('RGB',(1110,390),'#F3F3EF')
    d=ImageDraw.Draw(image)
    d.rectangle((0,0,1110,57),fill='#30362F')
    d.text((24,14),'예시 증적 이미지 · 실제 테스트 실행 화면이 아닙니다.',font=font,fill='white')
    d.rounded_rectangle((30,82,1080,360),radius=12,fill='white',outline='#D1D5CB',width=2)
    d.text((58,102),'로그인 화면',font=title,fill='#30362F')
    d.text((58,155),'사용자명',font=small,fill='#657060')
    d.rectangle((58,183,620,221),outline='#D1D5CB',width=2)
    d.text((73,188),'test-user' if failed else '',font=small,fill='#30362F')
    d.text((58,240),'비밀번호',font=small,fill='#657060')
    d.rectangle((58,268,620,306),outline='#D1D5CB',width=2)
    d.text((73,273),'********' if failed else '',font=small,fill='#30362F')
    d.rectangle((700,180,1035,308),fill='#FBE7E4' if failed else '#EEF0E9')
    d.text((721,196),'검증 실패 예시' if failed else '화면 표시 확인 예시',font=font,fill='#30362F')
    d.text((721,240),'로그인 완료 요소 없음' if failed else '사용자명 입력란 표시',font=small,fill='#657060')
    d.text((721,268),'제한 시간 10초 초과' if failed else '보고 단계: LOGIN-01',font=small,fill='#657060')
    image.save(base/filename)
