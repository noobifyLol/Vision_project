# Vision_project

Error : 
(Pre 12/10/26) None 

12/10/26, the java ONX file that we imported had a incorrect scalar conversion bug :

rotation_matrix = cv2.getRotationMatrix2D(image_center, int(angle), 1)
# TypeError: only 0-dimensional arrays can be converted to Python scalars

